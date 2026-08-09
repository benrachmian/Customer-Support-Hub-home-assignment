package com.surense.supporthub.repository;

import com.surense.supporthub.entity.Ticket;
import com.surense.supporthub.entity.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Every finder fetches the owner eagerly. TicketResponse reads the owner's
 * username, and without the graph each row in a page would trigger its own
 * select for the lazy association.
 */
public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    @Override
    @EntityGraph(attributePaths = "owner")
    Optional<Ticket> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = "owner")
    Page<Ticket> findAll(Pageable pageable);

    /** A customer's own tickets - leftmost prefix of idx_tickets_owner_status. */
    @EntityGraph(attributePaths = "owner")
    Page<Ticket> findByOwner_Id(UUID ownerId, Pageable pageable);

    @EntityGraph(attributePaths = "owner")
    Page<Ticket> findByOwner_IdAndStatus(UUID ownerId, TicketStatus status, Pageable pageable);

    /**
     * The query the schema was shaped around. Only customers carry a non-null
     * agent, so admin- and agent-owned tickets drop out of the join with no
     * role filter needed.
     */
    @EntityGraph(attributePaths = "owner")
    Page<Ticket> findByOwner_Agent_Id(UUID agentId, Pageable pageable);

    @EntityGraph(attributePaths = "owner")
    Page<Ticket> findByOwner_Agent_IdAndStatus(UUID agentId, TicketStatus status, Pageable pageable);

    /** Admin-wide filter. No index serves status alone; see idx_tickets_owner_status. */
    @EntityGraph(attributePaths = "owner")
    Page<Ticket> findByStatus(TicketStatus status, Pageable pageable);
}
