package com.paywave.notification.dto;

import com.paywave.notification.entity.Notification;

import java.time.Instant;

public record NotificationResponse(Long id, String channel, String title, String message, Instant createdAt) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getChannel().name(), n.getTitle(), n.getMessage(),
                n.getCreatedAt());
    }
}
