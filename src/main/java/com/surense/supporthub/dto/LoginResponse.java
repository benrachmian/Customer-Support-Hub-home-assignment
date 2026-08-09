package com.surense.supporthub.dto;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}
