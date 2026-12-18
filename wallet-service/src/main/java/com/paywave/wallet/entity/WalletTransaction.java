package com.paywave.wallet.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/** Append-only ledger. The balance can always be explained by summing these rows. */
@Entity
@Table(name = "wallet_transactions")
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long walletId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TransactionType type;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    /** paymentId for bill payments, null for top-ups and the welcome bonus. */
    @Column(length = 36)
    private String reference;

    @Column(nullable = false, length = 120)
    private String description;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected WalletTransaction() {
        // for JPA
    }

    public WalletTransaction(Long walletId, TransactionType type, BigDecimal amount,
                             BigDecimal balanceAfter, String reference, String description) {
        this.walletId = walletId;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.reference = reference;
        this.description = description;
    }

    public Long getId() { return id; }
    public Long getWalletId() { return walletId; }
    public TransactionType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public String getReference() { return reference; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }
}
