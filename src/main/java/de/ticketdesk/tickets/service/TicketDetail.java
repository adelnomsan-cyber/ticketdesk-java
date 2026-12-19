package de.ticketdesk.tickets.service;

import de.ticketdesk.audit.domain.AuditEvent;
import de.ticketdesk.tickets.domain.Attachment;
import de.ticketdesk.tickets.domain.Comment;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.domain.TicketStatus;
import java.util.List;

/** Everything the ticket detail page needs, already filtered for the viewer's role. */
public record TicketDetail(Ticket ticket, List<Comment> comments, List<Attachment> attachments,
                           List<AuditEvent> auditTrail, List<TicketStatus> availableTransitions) {
}
