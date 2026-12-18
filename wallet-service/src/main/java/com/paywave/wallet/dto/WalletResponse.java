package com.paywave.wallet.dto;

import com.paywave.wallet.entity.Wallet;

import java.math.BigDecimal;
import java.time.Instant;

public record WalletResponse(Long walletId, Long userId, BigDecimal balance, String currency, Instant updatedAt) {

    public static WalletResponse from(Wallet w) {
        return new WalletResponse(w.getId(), w.getUserId(), w.getBalance(), w.getCurrency(), w.getUpdatedAt());
    }
}
