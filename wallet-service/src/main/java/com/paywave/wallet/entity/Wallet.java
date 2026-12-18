package com.paywave.wallet.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "wallets")
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** One wallet per user. userId comes from auth-service; we never join to its tables. */
    @Column(nullable = false, unique = true)
    private Long userId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    /**
     * Optimistic locking: every update checks the version it read is still current.
     * If two updates race, the second one fails instead of silently overwriting the first (lost update).
     */
    @Version
    private Long version;

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected Wallet() {
        // for JPA
    }

    public Wallet(Long userId, BigDecimal openingBalance) {
        this.userId = userId;
        this.balance = openingBalance;
    }

    public boolean canPay(BigDecimal amount) {
        return balance.compareTo(amount) >= 0;
    }

    public void debit(BigDecimal amount) {
        if (!canPay(amount)) {
            throw new IllegalStateException("Insufficient balance");
        }
        balance = balance.subtract(amount);
        updatedAt = Instant.now();
    }

    public void credit(BigDecimal amount) {
        balance = balance.add(amount);
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public BigDecimal getBalance() { return balance; }
    public String getCurrency() { return currency; }
    public Long getVersion() { return version; }
    public Instant getUpdatedAt() { return updatedAt; }
}
