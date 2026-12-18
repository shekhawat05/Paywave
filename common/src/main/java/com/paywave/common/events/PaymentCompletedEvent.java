package com.paywave.common.events;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Published by wallet-service after the wallet was debited.
 * payment-service marks the payment SUCCESS; notification-service sends a receipt.
 */
public record PaymentCompletedEvent(
        String eventId,
        String paymentId,
        Long userId,
        String billerName,
        BigDecimal amount,
        BigDecimal balanceAfter,
        Instant occurredAt) {
}
