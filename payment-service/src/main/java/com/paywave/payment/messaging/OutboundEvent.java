package com.paywave.payment.messaging;

/**
 * A Kafka message we want to send, raised as a Spring application event inside a DB transaction.
 * It is only sent to Kafka once that transaction has committed (see {@link KafkaEventPublisher}).
 */
public record OutboundEvent(String topic, String key, Object payload) {
}
