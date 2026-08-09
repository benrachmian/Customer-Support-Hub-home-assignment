package com.surense.supporthub.dto;

import com.surense.supporthub.entity.TicketStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateTicketStatusRequest(

        @NotNull
        TicketStatus status
) {
}
