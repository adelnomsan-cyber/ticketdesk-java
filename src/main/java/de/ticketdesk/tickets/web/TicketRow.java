package de.ticketdesk.tickets.web;

import de.ticketdesk.tickets.domain.Ticket;
import java.time.Instant;

/** A ticket plus the SLA facts a list or detail page needs, computed from the injected clock. */
public record TicketRow(Ticket ticket, boolean overdue, long minutesUntilDue) {

    public static TicketRow of(Ticket ticket, Instant now) {
        boolean overdue = ticket.getStatus().isOpenLike() && ticket.getDueAt().isBefore(now);
        long minutes = java.time.Duration.between(now, ticket.getDueAt()).toMinutes();
        return new TicketRow(ticket, overdue, minutes);
    }
}
