package de.ticketdesk.users.persistence;

import de.ticketdesk.users.domain.Membership;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    boolean existsByTeamIdAndUserId(UUID teamId, UUID userId);

    @Query("select m.team.id from Membership m where m.user.id = :userId")
    List<UUID> findTeamIdsByUserId(@Param("userId") UUID userId);

    @Query("select m from Membership m join fetch m.user where m.team.id = :teamId")
    List<Membership> findByTeamId(@Param("teamId") UUID teamId);

    void deleteByTeamIdAndUserId(UUID teamId, UUID userId);
}
