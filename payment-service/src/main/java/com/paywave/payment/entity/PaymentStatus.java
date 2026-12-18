package com.paywave.payment.entity;

/** PENDING -> SUCCESS or PENDING -> FAILED. Never back. */
public enum PaymentStatus {
    PENDING, SUCCESS, FAILED
}
