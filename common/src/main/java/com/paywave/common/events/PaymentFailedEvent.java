package com.paywave.common.events;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Published by wallet-service when the debit is refused (for example, not enough balance).
 * payment-service marks the payment FAILED; notification-service tells the user why.
 */
public record PaymentFailedEvent(
        String eventId,
        String paymentId,
        Long userId,
        String billerName,
        BigDecimal amount,
        String reason,
        Instant occurredAt) {
}
