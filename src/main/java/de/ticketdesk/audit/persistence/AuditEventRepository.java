package de.ticketdesk.audit.persistence;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.audit.domain.AuditEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {

    Page<AuditEvent> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<AuditEvent> findByActionOrderByCreatedAtDesc(AuditAction action, Pageable pageable);

    List<AuditEvent> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);

    long countByActionAndTicketId(AuditAction action, UUID ticketId);
}
