package de.ticketdesk.tickets.persistence;

import de.ticketdesk.tickets.domain.Priority;
import de.ticketdesk.tickets.domain.Ticket;
import de.ticketdesk.tickets.domain.TicketStatus;
import de.ticketdesk.users.domain.User;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    @Query(value = "select nextval('ticket_ref_seq')", nativeQuery = true)
    long nextRefNumber();

    @Query("""
        select t from Ticket t
          join fetch t.requester
          join fetch t.team
          join fetch t.category
          left join fetch t.assignedTo
        where t.id = :id
        """)
    Optional<Ticket> findDetailedById(@Param("id") UUID id);

    /**
     * Atomic claim: only one transaction can move a ticket from OPEN to IN_PROGRESS because the
     * UPDATE is guarded by the current status and the row lock is held until commit. A second
     * caller updates zero rows and reports a conflict instead of overwriting the assignment.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Ticket t
           set t.status = :inProgress,
               t.assignedTo = :agent,
               t.version = t.version + 1
         where t.id = :ticketId
           and t.status = :open
        """)
    int claimOpenTicket(@Param("ticketId") UUID ticketId, @Param("agent") User agent,
                        @Param("open") TicketStatus open, @Param("inProgress") TicketStatus inProgress);

    @Query(value = """
        select t from Ticket t
          join fetch t.requester
          join fetch t.team
          join fetch t.category
          left join fetch t.assignedTo
        where (:allRequesters = true or t.requester.id = :requesterId)
          and (:allTeams = true or t.team.id in :teamIds)
          and (:status is null or t.status = :status)
          and (:priority is null or t.priority = :priority)
          and (:query is null or lower(t.title) like :query or lower(t.ref) like :query)
        order by t.createdAt desc
        """,
        countQuery = """
        select count(t) from Ticket t
        where (:allRequesters = true or t.requester.id = :requesterId)
          and (:allTeams = true or t.team.id in :teamIds)
          and (:status is null or t.status = :status)
          and (:priority is null or t.priority = :priority)
          and (:query is null or lower(t.title) like :query or lower(t.ref) like :query)
        """)
    Page<Ticket> search(@Param("allRequesters") boolean allRequesters,
                        @Param("requesterId") UUID requesterId,
                        @Param("allTeams") boolean allTeams,
                        @Param("teamIds") Collection<UUID> teamIds,
                        @Param("status") TicketStatus status,
                        @Param("priority") Priority priority,
                        @Param("query") String query,
                        Pageable pageable);

    @Query("""
        select count(t) from Ticket t
        where t.status in :statuses
          and (:teamId is null or t.team.id = :teamId)
        """)
    long countByStatusIn(@Param("statuses") Collection<TicketStatus> statuses, @Param("teamId") UUID teamId);

    @Query("""
        select count(t) from Ticket t
        where t.status in :statuses
          and t.dueAt < :now
          and (:teamId is null or t.team.id = :teamId)
        """)
    long countOverdue(@Param("statuses") Collection<TicketStatus> statuses, @Param("now") Instant now,
                      @Param("teamId") UUID teamId);

    @Query("""
        select t.priority, count(t) from Ticket t
        where t.status in :statuses
          and (:teamId is null or t.team.id = :teamId)
        group by t.priority
        """)
    List<Object[]> countByPriority(@Param("statuses") Collection<TicketStatus> statuses,
                                   @Param("teamId") UUID teamId);

    @Query("""
        select t.priority, count(t) from Ticket t
        where t.status in :statuses
          and t.dueAt < :now
          and (:teamId is null or t.team.id = :teamId)
        group by t.priority
        """)
    List<Object[]> countOverdueByPriority(@Param("statuses") Collection<TicketStatus> statuses,
                                          @Param("now") Instant now, @Param("teamId") UUID teamId);

    @Query("""
        select t.priority, t.createdAt, t.resolvedAt from Ticket t
        where t.resolvedAt is not null
          and t.resolvedAt >= :from
          and (:teamId is null or t.team.id = :teamId)
        """)
    List<Object[]> findResolutionTimes(@Param("from") Instant from, @Param("teamId") UUID teamId);

    @Query("""
        select t from Ticket t
          join fetch t.requester
          join fetch t.team
          join fetch t.category
          left join fetch t.assignedTo
        where t.requester.id = :requesterId
        order by t.createdAt desc
        """)
    List<Ticket> findRecentByRequester(@Param("requesterId") UUID requesterId, Pageable pageable);

    long countByStatusInAndRequesterId(Collection<TicketStatus> statuses, UUID requesterId);
}
