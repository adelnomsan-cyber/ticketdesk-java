package de.ticketdesk.tickets.domain;

/** Ticket lifecycle. Legal transitions are decided by {@code TicketPolicy}, not by this enum. */
public enum TicketStatus {
    OPEN,
    IN_PROGRESS,
    RESOLVED,
    CLOSED;

    public boolean isOpenLike() {
        return this == OPEN || this == IN_PROGRESS;
    }
}
