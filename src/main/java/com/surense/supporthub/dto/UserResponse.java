package com.surense.supporthub.dto;

import com.surense.supporthub.entity.Role;
import com.surense.supporthub.entity.User;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String username,
        String fullName,
        String email,
        Role role,
        UUID agentId,
        Instant createdAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getAgent() == null ? null : user.getAgent().getId(),
                user.getCreatedAt()
        );
    }
}
