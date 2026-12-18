package de.ticketdesk.demo;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.audit.domain.AuditEvent;
import de.ticketdesk.audit.persistence.AuditEventRepository;
import de.ticketdesk.tickets.domain.Category;
import de.ticketdesk.tickets.domain.Comment;
import de.ticketdesk.tickets.domain.CommentVisibility;
import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.domain.TicketStatus;
import de.ticketdesk.tickets.persistence.CategoryRepository;
import de.ticketdesk.tickets.persistence.CommentRepository;
import de.ticketdesk.tickets.persistence.TicketRepository;
import de.ticketdesk.tickets.policy.SlaPolicy;
import de.ticketdesk.users.domain.Membership;
import de.ticketdesk.users.domain.Role;
import de.ticketdesk.users.domain.Team;
import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.persistence.MembershipRepository;
import de.ticketdesk.users.persistence.TeamRepository;
import de.ticketdesk.users.persistence.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Synthetic demo data: accounts, team memberships and a handful of tickets in different states so
 * every screen and the SLA report have something to show. No real customer or applicant data.
 * Idempotent: re-running it on an existing database changes nothing.
 */
@Component
@ConditionalOnProperty(name = "ticketdesk.demo.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements ApplicationRunner {

    private final UserRepository users;
    private final TeamRepository teams;
    private final MembershipRepository memberships;
    private final CategoryRepository categories;
    private final TicketRepository tickets;
    private final CommentRepository comments;
    private final AuditEventRepository auditEvents;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String demoPassword;

    public DemoDataSeeder(UserRepository users, TeamRepository teams, MembershipRepository memberships,
                          CategoryRepository categories, TicketRepository tickets, CommentRepository comments,
                          AuditEventRepository auditEvents, PasswordEncoder passwordEncoder, Clock clock,
                          @Value("${ticketdesk.demo.password:TicketDesk#2026}") String demoPassword) {
        this.users = users;
        this.teams = teams;
        this.memberships = memberships;
        this.categories = categories;
        this.tickets = tickets;
        this.comments = comments;
        this.auditEvents = auditEvents;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Instant now = clock.instant();
        Team serviceDesk = teams.findByName("Service Desk")
            .orElseThrow(() -> new IllegalStateException("Service Desk team is missing (V2 migration)."));
        Team workplaceIt = teams.findByName("Workplace IT")
            .orElseThrow(() -> new IllegalStateException("Workplace IT team is missing (V2 migration)."));

        User admin = user("admin@ticketdesk.local", "Nadia Admin", Role.ADMIN, now);
        User agent1 = user("agent1@ticketdesk.local", "Omar Agent", Role.AGENT, now);
        User agent2 = user("agent2@ticketdesk.local", "Lena Agent", Role.AGENT, now);
        User requester1 = user("requester1@ticketdesk.local", "Tarek Requester", Role.REQUESTER, now);
        User requester2 = user("requester2@ticketdesk.local", "Mona Requester", Role.REQUESTER, now);
        user("disabled@ticketdesk.local", "Dieter Disabled", Role.REQUESTER, now, false);

        membership(serviceDesk, agent1);
        membership(serviceDesk, agent2);
        membership(workplaceIt, agent2);

        if (tickets.count() > 0) {
            return;
        }

        Category hardware = category("Hardware");
        Category software = category("Software");
        Category network = category("Network");
        Category access = category("Access & Accounts");

        Ticket boot = ticket("Laptop does not boot after the update", "After the Windows update this morning the "
            + "laptop shows the vendor logo and restarts. I cannot reach my files.", hardware, requester1, serviceDesk,
            Priority.P2, TicketStatus.OPEN, now.minus(Duration.ofHours(6)), null, now.minus(Duration.ofHours(6)));
        audit(boot, requester1, AuditAction.TICKET_CREATED, null, "priority P2");

        Ticket vpn = ticket("VPN connection drops every ten minutes", "The VPN client disconnects every ten "
            + "minutes and the reconnect takes a minute. Home office is blocked by this.", network, requester2,
            serviceDesk, Priority.P1, TicketStatus.IN_PROGRESS, now.minus(Duration.ofHours(6)), null,
            now.minus(Duration.ofHours(6)));
        vpn.assignTo(agent1);
        tickets.save(vpn);
        audit(vpn, requester2, AuditAction.TICKET_CREATED, null, "priority P1");
        audit(vpn, agent1, AuditAction.TICKET_CLAIMED, "OPEN", "IN_PROGRESS by " + agent1.getDisplayName());
        comment(vpn, agent1, "VPN logs show repeated MTU negotiation failures. Testing a lower MTU with the "
            + "network team.", CommentVisibility.INTERNAL, now.minus(Duration.ofHours(4)));
        comment(vpn, agent1, "We are testing a fix with the network team. You can work from the office in the "
            + "meantime.", CommentVisibility.PUBLIC, now.minus(Duration.ofHours(3)));

        Ticket printer = ticket("Printer on the second floor jams on every job", "Every print job stops with a "
            + "paper jam although no paper is stuck.", hardware, requester1, serviceDesk, Priority.P3,
            TicketStatus.RESOLVED, now.minus(Duration.ofDays(3)), now.minus(Duration.ofDays(2)),
            now.minus(Duration.ofDays(3)));
        printer.assignTo(agent2);
        tickets.save(printer);
        audit(printer, requester1, AuditAction.TICKET_CREATED, null, "priority P3");
        audit(printer, agent2, AuditAction.TICKET_CLAIMED, "OPEN", "IN_PROGRESS by " + agent2.getDisplayName());
        audit(printer, agent2, AuditAction.TICKET_STATUS_CHANGED, "IN_PROGRESS", "RESOLVED");
        comment(printer, agent2, "Replaced the pickup roller and cleaned the feed path. Please confirm whether "
            + "printing works again.", CommentVisibility.PUBLIC, now.minus(Duration.ofDays(2)));

        Ticket starter = ticket("New starter needs an account and a laptop", "Our new colleague starts on Monday "
            + "and needs an email account, a laptop and access to the shared drive.", access, requester2, serviceDesk,
            Priority.P2, TicketStatus.RESOLVED, now.minus(Duration.ofDays(5)), now.minus(Duration.ofDays(4)),
            now.minus(Duration.ofDays(5)));
        starter.assignTo(agent1);
        tickets.save(starter);
        audit(starter, requester2, AuditAction.TICKET_CREATED, null, "priority P2");
        audit(starter, agent1, AuditAction.TICKET_STATUS_CHANGED, "IN_PROGRESS", "RESOLVED");
        comment(starter, agent1, "Account created, laptop handed over, drive access granted. Welcome pack is "
            + "with the team lead.", CommentVisibility.PUBLIC, now.minus(Duration.ofDays(4)));

        Ticket monitor = ticket("Monitor flickers on the docking station", "The external monitor flickers when "
            + "the laptop is docked. A different cable did not help.", hardware, requester1, serviceDesk,
            Priority.P4, TicketStatus.CLOSED, now.minus(Duration.ofDays(10)), now.minus(Duration.ofDays(9)),
            now.minus(Duration.ofDays(10)));
        monitor.assignTo(agent2);
        tickets.save(monitor);
        audit(monitor, requester1, AuditAction.TICKET_CREATED, null, "priority P4");
        audit(monitor, agent2, AuditAction.TICKET_STATUS_CHANGED, "RESOLVED", "CLOSED");

        Ticket drive = ticket("Cannot open the finance shared drive", "Opening the finance share shows an access "
            + "denied message since this morning.", access, requester2, serviceDesk, Priority.P2, TicketStatus.OPEN,
            now.minus(Duration.ofHours(30)), null, now.minus(Duration.ofHours(30)));
        audit(drive, requester2, AuditAction.TICKET_CREATED, null, "priority P2");

        Ticket secondMonitor = ticket("Request: second monitor for the desk", "I would like a second monitor for "
            + "spreadsheet work.", hardware, requester1, serviceDesk, Priority.P4, TicketStatus.OPEN,
            now.minus(Duration.ofHours(1)), null, now.minus(Duration.ofHours(1)));
        audit(secondMonitor, requester1, AuditAction.TICKET_CREATED, null, "priority P4");

        ticket("Shared mailbox rules stopped working", "Rules in the team mailbox no longer move incoming mail "
            + "into the folders.", software, requester2, serviceDesk, Priority.P3, TicketStatus.OPEN,
            now.minus(Duration.ofHours(12)), null, now.minus(Duration.ofHours(12)));
    }

    private User user(String email, String displayName, Role role, Instant now) {
        return user(email, displayName, role, now, true);
    }

    private User user(String email, String displayName, Role role, Instant now, boolean active) {
        return users.findByEmail(email).orElseGet(() -> users.save(new User(UUID.randomUUID(), email, displayName,
            passwordEncoder.encode(demoPassword), role, active, now)));
    }

    private void membership(Team team, User agent) {
        if (!memberships.existsByTeamIdAndUserId(team.getId(), agent.getId())) {
            memberships.save(new Membership(UUID.randomUUID(), team, agent));
        }
    }

    private Category category(String name) {
        return categories.findAllByOrderByNameAsc().stream()
            .filter(c -> c.getName().equals(name))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Category " + name + " is missing (V2 migration)."));
    }

    private Ticket ticket(String title, String description, Category category, User requester, Team team,
                          Priority priority, TicketStatus status, Instant createdAt, Instant resolvedAt,
                          Instant dueBase) {
        String ref = "TD-" + String.format(Locale.ROOT, "%06d", tickets.nextRefNumber());
        Ticket ticket = new Ticket(UUID.randomUUID(), ref, title, description, category, requester, team, priority,
            status, SlaPolicy.dueAt(dueBase, priority), resolvedAt, createdAt);
        return tickets.save(ticket);
    }

    private void comment(Ticket ticket, User author, String body, CommentVisibility visibility, Instant at) {
        comments.save(new Comment(UUID.randomUUID(), ticket, author, body, visibility, at));
    }

    private void audit(Ticket ticket, User actor, AuditAction action, String oldValue, String newValue) {
        auditEvents.save(new AuditEvent(UUID.randomUUID(), actor.getId(), ticket.getId(), action, oldValue,
            newValue, clock.instant()));
    }
}
