package com.surense.supporthub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateCustomerRequest(

        @NotBlank
        @Size(min = 3, max = 50)
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "may contain only letters, digits, dot, underscore and hyphen")
        String username,

        /* BCrypt silently ignores anything past 72 bytes, so accepting longer
           would mean two different passwords could both let you in. */
        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @NotBlank
        @Size(max = 120)
        String fullName,

        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        /* Required when an admin creates the customer, since an admin has no
           agent of their own. Agents leave it out; supplying someone else's is
           rejected rather than ignored. */
        UUID agentId
) {
}
