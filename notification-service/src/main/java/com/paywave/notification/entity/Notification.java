package com.paywave.notification.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique: the same Kafka event delivered twice still makes one notification. */
    @Column(nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Channel channel;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Notification() {
        // for JPA
    }

    public Notification(String eventId, Long userId, Channel channel, String title, String message) {
        this.eventId = eventId;
        this.userId = userId;
        this.channel = channel;
        this.title = title;
        this.message = message;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public Long getUserId() { return userId; }
    public Channel getChannel() { return channel; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
