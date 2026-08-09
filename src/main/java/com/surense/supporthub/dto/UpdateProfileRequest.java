package com.surense.supporthub.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.surense.supporthub.validation.NullOrNotBlank;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * PATCH semantics: a null field means "leave unchanged".
 */
public record UpdateProfileRequest(

        @NullOrNotBlank
        @Size(max = 120)
        String fullName,

        @NullOrNotBlank
        @Email
        @Size(max = 255)
        String email
) {

    @JsonIgnore
    @AssertTrue(message = "at least one field must be provided")
    public boolean isAnyFieldPresent() {
        return fullName != null || email != null;
    }
}
