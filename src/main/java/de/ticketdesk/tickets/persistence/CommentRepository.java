package de.ticketdesk.tickets.persistence;

import de.ticketdesk.tickets.domain.Comment;
import de.ticketdesk.tickets.domain.CommentVisibility;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

    @EntityGraph(attributePaths = "author")
    List<Comment> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);

    @EntityGraph(attributePaths = "author")
    List<Comment> findByTicketIdAndVisibilityOrderByCreatedAtAsc(UUID ticketId, CommentVisibility visibility);
}
