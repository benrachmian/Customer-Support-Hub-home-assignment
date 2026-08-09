package com.surense.supporthub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateTicketRequest(

        @NotBlank
        @Size(max = 200)
        String subject,

        @NotBlank
        @Size(max = 5000)
        String description,

        /* Only an admin may set this. A customer leaving it out gets their own
           ticket; a customer naming someone else is rejected. */
        UUID ownerId
) {
}
