package de.ticketdesk.audit.service;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.audit.domain.AuditEvent;
import de.ticketdesk.audit.persistence.AuditEventRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit entries inside the caller's transaction, so a rejected state change can never leave
 * a partial audit trail behind.
 */
@Service
public class AuditService {

    private static final int MAX_VALUE_LENGTH = 400;

    private final AuditEventRepository auditEvents;
    private final Clock clock;

    public AuditService(AuditEventRepository auditEvents, Clock clock) {
        this.auditEvents = auditEvents;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(UUID actorId, UUID ticketId, AuditAction action, String oldValue, String newValue) {
        auditEvents.save(new AuditEvent(UUID.randomUUID(), actorId, ticketId, action,
            truncate(oldValue), truncate(newValue), clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<AuditEvent> forTicket(UUID ticketId) {
        return auditEvents.findByTicketIdOrderByCreatedAtAsc(ticketId);
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= MAX_VALUE_LENGTH ? value : value.substring(0, MAX_VALUE_LENGTH);
    }
}
