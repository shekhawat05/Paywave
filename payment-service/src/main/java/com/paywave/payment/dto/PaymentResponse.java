package com.paywave.payment.dto;

import com.paywave.payment.entity.Payment;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        String id,
        String billerName,
        String billType,
        String consumerNumber,
        BigDecimal amount,
        String status,
        String failureReason,
        Instant createdAt,
        Instant updatedAt) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getBillerName(), p.getBillType().name(), p.getConsumerNumber(),
                p.getAmount(), p.getStatus().name(), p.getFailureReason(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
