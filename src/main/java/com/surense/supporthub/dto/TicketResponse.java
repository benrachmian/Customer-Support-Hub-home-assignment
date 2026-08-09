package com.surense.supporthub.dto;

import com.surense.supporthub.entity.Ticket;
import com.surense.supporthub.entity.TicketStatus;

import java.time.Instant;
import java.util.UUID;

public record TicketResponse(
        UUID id,
        String subject,
        String description,
        TicketStatus status,
        UUID ownerId,
        String ownerUsername,
        Instant createdAt,
        Instant updatedAt
) {

    /**
     * Reading ownerUsername initialises the lazy owner association, so every
     * query feeding this must fetch it eagerly or a page of 20 tickets becomes
     * 21 queries.
     */
    public static TicketResponse from(Ticket ticket) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getSubject(),
                ticket.getDescription(),
                ticket.getStatus(),
                ticket.getOwner().getId(),
                ticket.getOwner().getUsername(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }
}
