package de.ticketdesk.tickets.service;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.audit.domain.AuditEvent;
import de.ticketdesk.audit.service.AuditService;
import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.common.ConflictException;
import de.ticketdesk.common.InvalidInputException;
import de.ticketdesk.common.ResourceNotFoundException;
import de.ticketdesk.tickets.domain.Attachment;
import de.ticketdesk.tickets.domain.Category;
import de.ticketdesk.tickets.domain.Comment;
import de.ticketdesk.tickets.domain.CommentVisibility;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.domain.TicketStatus;
import de.ticketdesk.tickets.persistence.AttachmentRepository;
import de.ticketdesk.tickets.persistence.CategoryRepository;
import de.ticketdesk.tickets.persistence.CommentRepository;
import de.ticketdesk.tickets.persistence.TicketRepository;
import de.ticketdesk.tickets.policy.SlaPolicy;
import de.ticketdesk.tickets.policy.TicketPolicy;
import de.ticketdesk.users.domain.Role;
import de.ticketdesk.users.domain.Team;
import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.persistence.MembershipRepository;
import de.ticketdesk.users.persistence.TeamRepository;
import de.ticketdesk.users.persistence.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketService {

    private static final UUID NO_TEAM_SENTINEL = UUID.fromString("00000000-0000-0000-0000-000000000000");
    private static final int MAX_COMMENT_LENGTH = 4000;

    private final TicketRepository tickets;
    private final CommentRepository comments;
    private final AttachmentRepository attachments;
    private final CategoryRepository categories;
    private final UserRepository users;
    private final TeamRepository teams;
    private final MembershipRepository memberships;
    private final AuditService audit;
    private final Clock clock;
    private final String defaultTeamName;
    private final Duration reopenWindow;

    public TicketService(TicketRepository tickets, CommentRepository comments, AttachmentRepository attachments,
                         CategoryRepository categories,
                         UserRepository users, TeamRepository teams, MembershipRepository memberships,
                         AuditService audit, Clock clock,
                         @Value("${ticketdesk.tickets.default-team:Service Desk}") String defaultTeamName,
                         @Value("${ticketdesk.sla.reopen-window-days:7}") long reopenWindowDays) {
        this.tickets = tickets;
        this.comments = comments;
        this.attachments = attachments;
        this.categories = categories;
        this.users = users;
        this.teams = teams;
        this.memberships = memberships;
        this.audit = audit;
        this.clock = clock;
        this.defaultTeamName = defaultTeamName;
        this.reopenWindow = Duration.ofDays(reopenWindowDays);
    }

    @Transactional
    public Ticket create(AppUserDetails actor, TicketCreateCommand command) {
        if (actor.role() != Role.REQUESTER && actor.role() != Role.ADMIN) {
            throw new InvalidInputException("Only requesters can create tickets through this form.");
        }
        Category category = categories.findById(command.categoryId())
            .filter(Category::isActive)
            .orElseThrow(() -> new InvalidInputException("Choose an active category."));
        User requester = users.findById(actor.id())
            .orElseThrow(() -> new ResourceNotFoundException("Unknown account."));
        Team team = teams.findByName(defaultTeamName)
            .orElseThrow(() -> new IllegalStateException("Default team '" + defaultTeamName + "' is missing."));

        Instant now = clock.instant();
        String ref = "TD-" + String.format(Locale.ROOT, "%06d", tickets.nextRefNumber());
        Ticket ticket = new Ticket(UUID.randomUUID(), ref, command.title().trim(), command.description().trim(),
            category, requester, team, command.priority(), TicketStatus.OPEN,
            SlaPolicy.dueAt(now, command.priority()), null, now);
        tickets.save(ticket);
        audit.record(actor.id(), ticket.getId(), AuditAction.TICKET_CREATED, null,
            ref + " priority " + command.priority() + " category " + category.getName());
        return ticket;
    }

    /**
     * Claims an OPEN ticket for an agent. The claim is an atomic conditional UPDATE, so two agents
     * clicking at the same moment produce exactly one winner and one 409 conflict.
     */
    @Transactional
    public Ticket claim(UUID ticketId, AppUserDetails actor) {
        requireStaff(actor);
        Ticket ticket = loadVisible(ticketId, actor);
        User agent = users.findById(actor.id())
            .orElseThrow(() -> new ResourceNotFoundException("Unknown account."));

        int updated = tickets.claimOpenTicket(ticketId, agent, TicketStatus.OPEN, TicketStatus.IN_PROGRESS);
        if (updated == 0) {
            throw new ConflictException("ALREADY_CLAIMED",
                "Ticket " + ticket.getRef() + " was claimed or changed by someone else. Reload the ticket.");
        }
        audit.record(actor.id(), ticketId, AuditAction.TICKET_CLAIMED, TicketStatus.OPEN.name(),
            TicketStatus.IN_PROGRESS.name() + " by " + agent.getDisplayName());
        return tickets.findDetailedById(ticketId).orElseThrow(() -> new ResourceNotFoundException("Unknown ticket."));
    }

    @Transactional
    public Ticket transition(UUID ticketId, AppUserDetails actor, TicketStatus target, long expectedVersion) {
        Ticket ticket = loadVisible(ticketId, actor);
        if (ticket.getVersion() != expectedVersion) {
            throw new ConflictException("STALE_VERSION",
                "This ticket changed since the page was loaded. Reload it and try again.");
        }
        Instant now = clock.instant();
        TicketPolicy.Decision decision = TicketPolicy.evaluate(actor.role(), actor.id(),
            ticket.getRequester().getId(), ticket.getStatus(), target, ticket.getResolvedAt(), now, reopenWindow);
        if (!decision.allowed()) {
            throw new ConflictException("TRANSITION_REJECTED", decision.message());
        }

        TicketStatus from = ticket.getStatus();
        User agent = users.findById(actor.id()).orElseThrow(() -> new ResourceNotFoundException("Unknown account."));
        switch (target) {
            case IN_PROGRESS -> ticket.startProgress(agent);
            case RESOLVED -> ticket.resolve(now);
            case CLOSED -> ticket.close();
            case OPEN -> ticket.reopen(now, SlaPolicy.dueAt(now, ticket.getPriority()));
        }
        tickets.saveAndFlush(ticket);
        audit.record(actor.id(), ticketId, AuditAction.TICKET_STATUS_CHANGED, from.name(), target.name());
        if (target == TicketStatus.OPEN) {
            audit.record(actor.id(), ticketId, AuditAction.TICKET_REOPENED, from.name(),
                "due " + ticket.getDueAt() + " priority " + ticket.getPriority());
        }
        return ticket;
    }

    @Transactional
    public Comment addComment(UUID ticketId, AppUserDetails actor, String body, CommentVisibility visibility) {
        if (body == null || body.isBlank()) {
            throw new InvalidInputException("A comment needs text.");
        }
        if (body.length() > MAX_COMMENT_LENGTH) {
            throw new InvalidInputException("A comment may not exceed " + MAX_COMMENT_LENGTH + " characters.");
        }
        Ticket ticket = loadVisible(ticketId, actor);
        User author = users.findById(actor.id()).orElseThrow(() -> new ResourceNotFoundException("Unknown account."));
        CommentVisibility effective = actor.role() == Role.REQUESTER ? CommentVisibility.PUBLIC : visibility;
        Comment comment = new Comment(UUID.randomUUID(), ticket, author, body.trim(), effective, clock.instant());
        comments.save(comment);
        audit.record(actor.id(), ticketId, AuditAction.COMMENT_ADDED, null, effective.name());
        return comment;
    }

    @Transactional
    public Ticket assign(UUID ticketId, AppUserDetails actor, UUID agentId) {
        if (actor.role() != Role.ADMIN) {
            throw new InvalidInputException("Only administrators can reassign tickets.");
        }
        Ticket ticket = loadVisible(ticketId, actor);
        User agent = users.findById(agentId)
            .orElseThrow(() -> new InvalidInputException("Choose an agent of the ticket team."));
        if (agent.getRole() != Role.AGENT) {
            throw new InvalidInputException("Tickets can only be assigned to support agents.");
        }
        if (!memberships.existsByTeamIdAndUserId(ticket.getTeam().getId(), agentId)) {
            throw new InvalidInputException("The agent is not a member of the ticket team.");
        }
        String previous = ticket.getAssignedTo() == null ? "unassigned" : ticket.getAssignedTo().getDisplayName();
        ticket.assignTo(agent);
        tickets.saveAndFlush(ticket);
        audit.record(actor.id(), ticketId, AuditAction.TICKET_ASSIGNED, previous, agent.getDisplayName());
        return ticket;
    }

    @Transactional(readOnly = true)
    public TicketDetail detail(UUID ticketId, AppUserDetails actor) {
        Ticket ticket = loadVisible(ticketId, actor);
        List<Comment> visibleComments = actor.role() == Role.REQUESTER
            ? comments.findByTicketIdAndVisibilityOrderByCreatedAtAsc(ticketId, CommentVisibility.PUBLIC)
            : comments.findByTicketIdOrderByCreatedAtAsc(ticketId);
        List<Attachment> files = attachments.findByTicketIdOrderByCreatedAtAsc(ticketId);
        List<AuditEvent> trail = actor.role() == Role.REQUESTER ? List.of() : audit.forTicket(ticketId);
        return new TicketDetail(ticket, visibleComments, files, trail, availableTransitions(ticket, actor));
    }

    @Transactional(readOnly = true)
    public Page<Ticket> search(AppUserDetails actor, TicketFilter filter, Pageable pageable) {
        boolean allRequesters = actor.role() != Role.REQUESTER;
        UUID requesterId = actor.role() == Role.REQUESTER ? actor.id() : NO_TEAM_SENTINEL;
        boolean allTeams = actor.role() != Role.AGENT;
        List<UUID> teamIds = actor.role() == Role.AGENT
            ? memberships.findTeamIdsByUserId(actor.id())
            : List.of(NO_TEAM_SENTINEL);
        if (teamIds.isEmpty()) {
            teamIds = List.of(NO_TEAM_SENTINEL);
        }
        return tickets.search(allRequesters, requesterId, allTeams, teamIds, filter.status(), filter.priority(),
            filter.normalizedQuery(), pageable);
    }

    @Transactional(readOnly = true)
    public List<Ticket> recentForRequester(UUID requesterId, int limit) {
        return tickets.findRecentByRequester(requesterId, org.springframework.data.domain.PageRequest.of(0, limit));
    }

    @Transactional(readOnly = true)
    public long countForRequester(UUID requesterId, List<TicketStatus> statuses) {
        return tickets.countByStatusInAndRequesterId(statuses, requesterId);
    }

    /** Re-derives the buttons the current user may press; the same policy runs again on submit. */
    private List<TicketStatus> availableTransitions(Ticket ticket, AppUserDetails actor) {
        List<TicketStatus> available = new ArrayList<>();
        for (TicketStatus target : TicketStatus.values()) {
            if (target == ticket.getStatus()) {
                continue;
            }
            if (TicketPolicy.evaluate(actor.role(), actor.id(), ticket.getRequester().getId(), ticket.getStatus(),
                target, ticket.getResolvedAt(), clock.instant(), reopenWindow).allowed()) {
                available.add(target);
            }
        }
        return available;
    }

    private void requireStaff(AppUserDetails actor) {
        if (actor.role() != Role.AGENT && actor.role() != Role.ADMIN) {
            throw new ResourceNotFoundException("Unknown ticket.");
        }
    }

    /** The same visibility rule as {@link #detail}, exposed for the attachment endpoints. */
    public Ticket requireVisible(UUID ticketId, AppUserDetails actor) {
        return loadVisible(ticketId, actor);
    }

    /**
     * Authorization is enforced in the service, never in the template: a requester only reaches
     * their own tickets, an agent only tickets of their teams, an admin everything. Anything else
     * answers 404 so the existence of a foreign ticket is not disclosed.
     */
    private Ticket loadVisible(UUID ticketId, AppUserDetails actor) {
        Ticket ticket = tickets.findDetailedById(ticketId)
            .orElseThrow(() -> new ResourceNotFoundException("Unknown ticket."));
        switch (actor.role()) {
            case ADMIN -> {
                return ticket;
            }
            case AGENT -> {
                if (!memberships.existsByTeamIdAndUserId(ticket.getTeam().getId(), actor.id())) {
                    throw new ResourceNotFoundException("Unknown ticket.");
                }
                return ticket;
            }
            case REQUESTER -> {
                if (!ticket.getRequester().getId().equals(actor.id())) {
                    throw new ResourceNotFoundException("Unknown ticket.");
                }
                return ticket;
            }
            default -> throw new ResourceNotFoundException("Unknown ticket.");
        }
    }
}
