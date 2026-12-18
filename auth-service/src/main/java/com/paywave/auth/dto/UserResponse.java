package com.paywave.auth.dto;

import com.paywave.auth.entity.AppUser;

import java.time.Instant;

/** What we return about a user. Note: no password hash. Never return entities directly. */
public record UserResponse(Long id, String username, String email, String fullName, String role, Instant createdAt) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(),
                user.getFullName(), user.getRole().name(), user.getCreatedAt());
    }
}
