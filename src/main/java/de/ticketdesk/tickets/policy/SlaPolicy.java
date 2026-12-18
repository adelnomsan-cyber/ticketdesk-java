package de.ticketdesk.tickets.policy;

import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.TicketStatus;
import java.time.Instant;

/** Calendar-hour SLA rules: P1 4h, P2 24h, P3 72h, P4 168h. No business-hour logic in the MVP. */
public final class SlaPolicy {

    private SlaPolicy() {
    }

    public static Instant dueAt(Instant createdAt, Priority priority) {
        return createdAt.plus(priority.sla());
    }

    public static boolean isOverdue(Instant dueAt, TicketStatus status, Instant now) {
        return status.isOpenLike() && dueAt.isBefore(now);
    }
}
