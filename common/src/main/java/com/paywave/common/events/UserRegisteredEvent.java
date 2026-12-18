package com.paywave.common.events;

import java.time.Instant;

/**
 * Published by auth-service after a user signs up.
 * wallet-service opens a wallet; notification-service sends a welcome message.
 */
public record UserRegisteredEvent(
        String eventId,
        Long userId,
        String username,
        String email,
        String fullName,
        Instant occurredAt) {
}
