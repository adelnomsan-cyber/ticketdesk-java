package de.ticketdesk.tickets.service;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.audit.service.AuditService;
import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.common.InvalidInputException;
import de.ticketdesk.common.ResourceNotFoundException;
import de.ticketdesk.tickets.domain.Attachment;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.persistence.AttachmentRepository;
import de.ticketdesk.users.domain.User;
import de.ticketdesk.users.persistence.UserRepository;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AttachmentService {

    private static final int MAX_NAME_LENGTH = 200;

    private final AttachmentRepository attachments;
    private final TicketService tickets;
    private final UserRepository users;
    private final AttachmentStore store;
    private final AuditService audit;
    private final Clock clock;

    public AttachmentService(AttachmentRepository attachments, TicketService tickets, UserRepository users,
                             AttachmentStore store, AuditService audit, Clock clock) {
        this.attachments = attachments;
        this.tickets = tickets;
        this.users = users;
        this.store = store;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Stores one file on a ticket the actor may see. The ticket check runs first, so a foreign
     * ticket answers 404 before a single byte is written.
     */
    @Transactional
    public Attachment upload(UUID ticketId, AppUserDetails actor, MultipartFile file) {
        Ticket ticket = tickets.requireVisible(ticketId, actor);
        if (file == null || file.isEmpty()) {
            throw new InvalidInputException("Choose a file to attach.");
        }
        if (file.getSize() > AttachmentTypes.MAX_BYTES) {
            throw new InvalidInputException("Attachments may not be larger than 10 MB.");
        }
        if (attachments.countByTicketId(ticketId) >= AttachmentTypes.MAX_PER_TICKET) {
            throw new InvalidInputException("A ticket holds at most " + AttachmentTypes.MAX_PER_TICKET
                + " attachments. Ask support to remove one first.");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new InvalidInputException("The upload could not be read. Try again.");
        }
        String contentType = AttachmentTypes.detect(content, file.getContentType());
        if (contentType == null) {
            throw new InvalidInputException("Only " + AttachmentTypes.SUPPORTED + " files can be attached.");
        }
        String filename = safeFilename(file.getOriginalFilename());
        User uploader = users.findById(actor.id())
            .orElseThrow(() -> new ResourceNotFoundException("Unknown account."));
        Attachment attachment = new Attachment(UUID.randomUUID(), ticket, uploader, filename, contentType,
            content.length, store.save(content), clock.instant());
        attachments.save(attachment);
        audit.record(actor.id(), ticketId, AuditAction.ATTACHMENT_ADDED, null,
            filename + " (" + content.length + " bytes, " + contentType + ")");
        return attachment;
    }

    @Transactional(readOnly = true)
    public List<Attachment> list(UUID ticketId) {
        return attachments.findByTicketIdOrderByCreatedAtAsc(ticketId);
    }

    /** Same visibility rule as the ticket itself: a foreign or hidden attachment answers 404. */
    @Transactional(readOnly = true)
    public AttachmentDownload download(UUID ticketId, UUID attachmentId, AppUserDetails actor) {
        tickets.requireVisible(ticketId, actor);
        Attachment attachment = attachments.findByIdAndTicketId(attachmentId, ticketId)
            .orElseThrow(() -> new ResourceNotFoundException("Unknown attachment."));
        Resource content = store.load(attachment.getStorageKey());
        if (!content.exists()) {
            throw new ResourceNotFoundException("The attachment file is missing on the server.");
        }
        return new AttachmentDownload(attachment, content);
    }

    /** Keeps only the last path segment and strips control characters, so no name can escape the store. */
    static String safeFilename(String raw) {
        if (raw == null) {
            return "attachment";
        }
        String name = raw.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
            return "attachment";
        }
        if (name.length() > MAX_NAME_LENGTH) {
            int dot = name.lastIndexOf('.');
            String extension = dot > 0 && name.length() - dot <= 12 ? name.substring(dot) : "";
            name = name.substring(0, MAX_NAME_LENGTH - extension.length()) + extension;
        }
        return name;
    }
}
