package com.surense.supporthub.repository;

import com.surense.supporthub.entity.Ticket;
import com.surense.supporthub.entity.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    Page<Ticket> findByOwner_Id(UUID ownerId, Pageable pageable);

    Page<Ticket> findByOwner_IdAndStatus(UUID ownerId, TicketStatus status, Pageable pageable);

    Page<Ticket> findByOwner_Agent_Id(UUID agentId, Pageable pageable);

    Page<Ticket> findByOwner_Agent_IdAndStatus(UUID agentId, TicketStatus status, Pageable pageable);

    Page<Ticket> findByStatus(TicketStatus status, Pageable pageable);
}
