package com.paywave.common.events;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Published by payment-service when a user asks to pay a bill.
 * wallet-service reacts by trying to debit the user's wallet.
 */
public record PaymentInitiatedEvent(
        String eventId,
        String paymentId,
        Long userId,
        String billerName,
        String billType,
        String consumerNumber,
        BigDecimal amount,
        Instant occurredAt) {
}
