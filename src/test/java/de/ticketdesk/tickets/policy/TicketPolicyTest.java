package de.ticketdesk.tickets.policy;

import static org.assertj.core.api.Assertions.assertThat;

import de.ticketdesk.tickets.domain.TicketStatus;
import de.ticketdesk.users.domain.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TicketPolicyTest {

    private static final UUID REQUESTER = UUID.randomUUID();
    private static final UUID OTHER_REQUESTER = UUID.randomUUID();
    private static final UUID AGENT = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-03-02T12:00:00Z");
    private static final Duration WINDOW = Duration.ofDays(7);

    private static TicketPolicy.Decision decide(Role role, UUID actor, TicketStatus from, TicketStatus to,
                                                Instant resolvedAt) {
        return TicketPolicy.evaluate(role, actor, REQUESTER, from, to, resolvedAt, NOW, WINDOW);
    }

    @Test
    @DisplayName("The documented workflow transitions are allowed for staff")
    void staffTransitions() {
        assertThat(decide(Role.AGENT, AGENT, TicketStatus.OPEN, TicketStatus.IN_PROGRESS, null).allowed()).isTrue();
        assertThat(decide(Role.ADMIN, UUID.randomUUID(), TicketStatus.OPEN, TicketStatus.IN_PROGRESS, null).allowed())
            .isTrue();
        assertThat(decide(Role.AGENT, AGENT, TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, null).allowed()).isTrue();
        assertThat(decide(Role.AGENT, AGENT, TicketStatus.RESOLVED, TicketStatus.CLOSED, NOW).allowed()).isTrue();
    }

    @Test
    @DisplayName("OPEN -> CLOSED is never allowed, not even for an administrator")
    void noDirectClose() {
        assertThat(decide(Role.AGENT, AGENT, TicketStatus.OPEN, TicketStatus.CLOSED, null).allowed()).isFalse();
        assertThat(decide(Role.ADMIN, UUID.randomUUID(), TicketStatus.OPEN, TicketStatus.CLOSED, null).allowed())
            .isFalse();
        assertThat(decide(Role.AGENT, AGENT, TicketStatus.IN_PROGRESS, TicketStatus.CLOSED, null).allowed())
            .isFalse();
    }

    @Test
    @DisplayName("A closed ticket cannot be moved at all")
    void closedIsFinal() {
        for (TicketStatus target : TicketStatus.values()) {
            if (target != TicketStatus.CLOSED) {
                assertThat(decide(Role.ADMIN, UUID.randomUUID(), TicketStatus.CLOSED, target, NOW).allowed())
                    .as("CLOSED -> %s", target)
                    .isFalse();
            }
        }
    }

    @Test
    @DisplayName("Requesters cannot resolve or start work")
    void requesterCannotResolve() {
        assertThat(decide(Role.REQUESTER, REQUESTER, TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, null).reason())
            .isEqualTo(TicketPolicy.Rejection.ROLE_NOT_ALLOWED);
        assertThat(decide(Role.REQUESTER, REQUESTER, TicketStatus.OPEN, TicketStatus.IN_PROGRESS, null).allowed())
            .isFalse();
    }

    @Test
    @DisplayName("Reopen is allowed for the owner inside the seven day window")
    void reopenInsideWindow() {
        Instant resolved = NOW.minus(Duration.ofDays(6));
        assertThat(decide(Role.REQUESTER, REQUESTER, TicketStatus.RESOLVED, TicketStatus.OPEN, resolved).allowed())
            .isTrue();
        Instant exactlySevenDays = NOW.minus(Duration.ofDays(7));
        assertThat(decide(Role.REQUESTER, REQUESTER, TicketStatus.RESOLVED, TicketStatus.OPEN, exactlySevenDays)
            .allowed()).isTrue();
    }

    @Test
    @DisplayName("Reopen is rejected after the window, for other requesters and for staff")
    void reopenOutsideWindow() {
        Instant resolved = NOW.minus(Duration.ofDays(8));
        TicketPolicy.Decision late = decide(Role.REQUESTER, REQUESTER, TicketStatus.RESOLVED, TicketStatus.OPEN,
            resolved);
        assertThat(late.allowed()).isFalse();
        assertThat(late.reason()).isEqualTo(TicketPolicy.Rejection.REOPEN_WINDOW_EXPIRED);

        TicketPolicy.Decision foreign = decide(Role.REQUESTER, OTHER_REQUESTER, TicketStatus.RESOLVED,
            TicketStatus.OPEN, NOW);
        assertThat(foreign.reason()).isEqualTo(TicketPolicy.Rejection.NOT_TICKET_OWNER);

        TicketPolicy.Decision staff = decide(Role.AGENT, AGENT, TicketStatus.RESOLVED, TicketStatus.OPEN, NOW);
        assertThat(staff.reason()).isEqualTo(TicketPolicy.Rejection.ROLE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("Same-status and unknown pairs are rejected as illegal transitions")
    void illegalPairs() {
        assertThat(decide(Role.ADMIN, UUID.randomUUID(), TicketStatus.OPEN, TicketStatus.OPEN, null).reason())
            .isEqualTo(TicketPolicy.Rejection.ILLEGAL_TRANSITION);
        assertThat(decide(Role.ADMIN, UUID.randomUUID(), TicketStatus.IN_PROGRESS, TicketStatus.OPEN, null).reason())
            .isEqualTo(TicketPolicy.Rejection.ILLEGAL_TRANSITION);
        assertThat(decide(Role.ADMIN, UUID.randomUUID(), TicketStatus.RESOLVED, TicketStatus.IN_PROGRESS, null)
            .reason()).isEqualTo(TicketPolicy.Rejection.ILLEGAL_TRANSITION);
    }
}
