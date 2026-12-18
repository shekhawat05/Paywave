package com.paywave.common.events;

/**
 * Single place for Kafka topic names, so a producer and a consumer can never disagree on a spelling.
 */
public final class Topics {

    public static final String USER_REGISTERED = "user.registered";
    public static final String PAYMENT_INITIATED = "payment.initiated";
    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";

    /** Messages that keep failing after retries are parked on "<topic>.DLT". */
    public static final String DLT_SUFFIX = ".DLT";

    private Topics() {
    }
}
