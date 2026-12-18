package com.paywave.payment.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_idempotency_key",
                columnNames = {"userId", "idempotencyKey"}))
public class Payment {

    /** UUID string, safe to show to users and to use as a Kafka message reference. */
    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 100)
    private String billerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BillType billType;

    @Column(nullable = false, length = 40)
    private String consumerNumber;

    /** Money is always BigDecimal, never double (0.1 + 0.2 != 0.3 in floating point). */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    private String failureReason;

    /** Sent by the client so a retried "Pay" click does not charge twice. */
    @Column(length = 64)
    private String idempotencyKey;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected Payment() {
        // for JPA
    }

    public Payment(String id, Long userId, String billerName, BillType billType,
                   String consumerNumber, BigDecimal amount, String idempotencyKey) {
        this.id = id;
        this.userId = userId;
        this.billerName = billerName;
        this.billType = billType;
        this.consumerNumber = consumerNumber;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;
    }

    /** Returns false when the payment was already settled, so a replayed event changes nothing. */
    public boolean markSuccess() {
        if (status != PaymentStatus.PENDING) {
            return false;
        }
        status = PaymentStatus.SUCCESS;
        updatedAt = Instant.now();
        return true;
    }

    public boolean markFailed(String reason) {
        if (status != PaymentStatus.PENDING) {
            return false;
        }
        status = PaymentStatus.FAILED;
        failureReason = reason;
        updatedAt = Instant.now();
        return true;
    }

    public String getId() { return id; }
    public Long getUserId() { return userId; }
    public String getBillerName() { return billerName; }
    public BillType getBillType() { return billType; }
    public String getConsumerNumber() { return consumerNumber; }
    public BigDecimal getAmount() { return amount; }
    public PaymentStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
