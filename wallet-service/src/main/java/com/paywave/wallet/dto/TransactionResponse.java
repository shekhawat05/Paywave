package com.paywave.wallet.dto;

import com.paywave.wallet.entity.WalletTransaction;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(Long id, String type, BigDecimal amount, BigDecimal balanceAfter,
                                  String reference, String description, Instant createdAt) {

    public static TransactionResponse from(WalletTransaction t) {
        return new TransactionResponse(t.getId(), t.getType().name(), t.getAmount(), t.getBalanceAfter(),
                t.getReference(), t.getDescription(), t.getCreatedAt());
    }
}
