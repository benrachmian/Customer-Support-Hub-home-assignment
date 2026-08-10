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
        Instant createdAt,
        Instant updatedAt
) {

    public static TicketResponse from(Ticket ticket) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getSubject(),
                ticket.getDescription(),
                ticket.getStatus(),
                // Only the id is read. It is the foreign key already present on
                // the ticket row, so the lazy owner is never loaded.
                ticket.getOwner().getId(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }
}
