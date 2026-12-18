package de.ticketdesk.users.service;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.audit.service.AuditService;
import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.common.InvalidInputException;
import de.ticketdesk.common.ResourceNotFoundException;
import de.ticketdesk.users.domain.Membership;
import de.ticketdesk.users.domain.Role;
import de.ticketdesk.users.domain.Team;
import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.persistence.MembershipRepository;
import de.ticketdesk.users.persistence.TeamRepository;
import de.ticketdesk.users.persistence.UserRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final int MIN_PASSWORD_LENGTH = 12;

    private final UserRepository users;
    private final TeamRepository teams;
    private final MembershipRepository memberships;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final Clock clock;

    public UserService(UserRepository users, TeamRepository teams, MembershipRepository memberships,
                       PasswordEncoder passwordEncoder, AuditService audit, Clock clock) {
        this.users = users;
        this.teams = teams;
        this.memberships = memberships;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<User> allUsers() {
        return users.findAllByOrderByDisplayNameAsc();
    }

    @Transactional(readOnly = true)
    public List<User> agents() {
        return users.findByRoleOrderByDisplayNameAsc(Role.AGENT);
    }

    @Transactional(readOnly = true)
    public List<Team> allTeams() {
        return teams.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public List<Membership> membershipsOf(UUID userId) {
        return memberships.findAll().stream()
            .filter(m -> m.getUser().getId().equals(userId))
            .toList();
    }

    @Transactional
    public User create(AppUserDetails actor, String email, String displayName, Role role, String rawPassword) {
        String normalized = User.normalizeEmail(email);
        if (normalized == null || !normalized.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new InvalidInputException("Enter a valid email address.");
        }
        if (users.existsByEmail(normalized)) {
            throw new InvalidInputException("An account with this email already exists.");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new InvalidInputException("Enter a display name.");
        }
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new InvalidInputException("The initial password needs at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        User user = new User(UUID.randomUUID(), normalized, displayName.trim(),
            passwordEncoder.encode(rawPassword), role, true, clock.instant());
        users.save(user);
        audit.record(actor.id(), null, AuditAction.USER_CREATED, null, normalized + " as " + role);
        return user;
    }

    @Transactional
    public User changeStatus(AppUserDetails actor, UUID userId, boolean active) {
        User user = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("Unknown account."));
        if (user.getId().equals(actor.id()) && !active) {
            throw new InvalidInputException("You cannot disable your own account.");
        }
        boolean previous = user.isActive();
        user.setActive(active);
        users.save(user);
        audit.record(actor.id(), null, AuditAction.USER_STATUS_CHANGED, user.getEmail() + " " + previous,
            user.getEmail() + " " + active);
        return user;
    }

    @Transactional
    public User changeRole(AppUserDetails actor, UUID userId, Role role) {
        User user = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("Unknown account."));
        if (user.getId().equals(actor.id()) && role != Role.ADMIN) {
            throw new InvalidInputException("You cannot remove your own administrator role.");
        }
        Role previous = user.getRole();
        user.setRole(role);
        users.save(user);
        audit.record(actor.id(), null, AuditAction.USER_ROLE_CHANGED, user.getEmail() + " " + previous,
            user.getEmail() + " " + role);
        return user;
    }

    @Transactional
    public void setTeams(AppUserDetails actor, UUID userId, List<UUID> teamIds) {
        User user = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("Unknown account."));
        if (user.getRole() != Role.AGENT && teamIds != null && !teamIds.isEmpty()) {
            throw new InvalidInputException("Only support agents belong to a team.");
        }
        List<Membership> existing = memberships.findAll().stream()
            .filter(m -> m.getUser().getId().equals(userId))
            .toList();
        existing.forEach(memberships::delete);
        StringBuilder applied = new StringBuilder();
        if (teamIds != null) {
            for (UUID teamId : teamIds) {
                Team team = teams.findById(teamId).orElseThrow(() -> new InvalidInputException("Unknown team."));
                memberships.save(new Membership(UUID.randomUUID(), team, user));
                applied.append(team.getName()).append(' ');
            }
        }
        audit.record(actor.id(), null, AuditAction.USER_TEAM_CHANGED, user.getEmail(),
            applied.isEmpty() ? "no team" : applied.toString().trim());
    }
}
