package de.ticketdesk.tickets.persistence;

import de.ticketdesk.tickets.domain.Attachment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    @EntityGraph(attributePaths = "uploader")
    List<Attachment> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);

    long countByTicketId(UUID ticketId);

    Optional<Attachment> findByIdAndTicketId(UUID id, UUID ticketId);
}
