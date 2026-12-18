package de.ticketdesk.tickets.service;

import de.ticketdesk.tickets.domain.Priority;
import java.util.UUID;

public record TicketCreateCommand(String title, String description, UUID categoryId, Priority priority) {
}
