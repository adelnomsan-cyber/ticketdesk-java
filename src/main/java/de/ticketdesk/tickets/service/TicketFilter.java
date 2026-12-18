package de.ticketdesk.tickets.service;

import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.TicketStatus;

public record TicketFilter(TicketStatus status, Priority priority, String query) {

    public static TicketFilter empty() {
        return new TicketFilter(null, null, null);
    }

    public String normalizedQuery() {
        if (query == null || query.isBlank()) {
            return null;
        }
        return "%" + query.trim().toLowerCase(java.util.Locale.ROOT) + "%";
    }
}
