package com.paywave.wallet.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Idempotent consumer: Kafka guarantees "at least once", so the same event can arrive twice
 * (consumer crashed after processing but before committing its offset, a rebalance, a producer retry...).
 * We record every eventId we handled IN THE SAME DB TRANSACTION as the debit. A second delivery finds
 * the row and is skipped, so a bill is never paid twice.
 */
@Entity
@Table(name = "processed_events")
public class ProcessedEvent {

    @Id
    private String eventId;

    private Instant processedAt = Instant.now();

    protected ProcessedEvent() {
        // for JPA
    }

    public ProcessedEvent(String eventId) {
        this.eventId = eventId;
    }

    public String getEventId() { return eventId; }
    public Instant getProcessedAt() { return processedAt; }
}
