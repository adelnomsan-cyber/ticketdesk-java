package de.ticketdesk.tickets.policy;

import static org.assertj.core.api.Assertions.assertThat;

import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.TicketStatus;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SlaPolicyTest {

    private static final Instant CREATED = Instant.parse("2026-03-02T08:00:00Z");

    @Test
    void dueDatesUseTheCalendarHourBudget() {
        assertThat(SlaPolicy.dueAt(CREATED, Priority.P1)).isEqualTo(CREATED.plus(Duration.ofHours(4)));
        assertThat(SlaPolicy.dueAt(CREATED, Priority.P2)).isEqualTo(CREATED.plus(Duration.ofHours(24)));
        assertThat(SlaPolicy.dueAt(CREATED, Priority.P3)).isEqualTo(CREATED.plus(Duration.ofHours(72)));
        assertThat(SlaPolicy.dueAt(CREATED, Priority.P4)).isEqualTo(CREATED.plus(Duration.ofHours(168)));
    }

    @Test
    void overdueOnlyCountsOpenTickets() {
        Instant due = CREATED.plus(Duration.ofHours(4));
        assertThat(SlaPolicy.isOverdue(due, TicketStatus.OPEN, due)).isFalse();
        assertThat(SlaPolicy.isOverdue(due, TicketStatus.OPEN, due.plusSeconds(1))).isTrue();
        assertThat(SlaPolicy.isOverdue(due, TicketStatus.IN_PROGRESS, due.plusSeconds(1))).isTrue();
        assertThat(SlaPolicy.isOverdue(due, TicketStatus.RESOLVED, due.plus(Duration.ofDays(1)))).isFalse();
        assertThat(SlaPolicy.isOverdue(due, TicketStatus.CLOSED, due.plus(Duration.ofDays(1)))).isFalse();
    }
}
