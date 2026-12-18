package com.paywave.payment.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends events to Kafka only AFTER the database transaction commits.
 *
 * Why: if we sent inside the transaction and the commit then failed, other services would react
 * to something that never happened. Publishing after commit removes that case.
 * (The opposite gap - commit succeeds but Kafka is down - is what the Transactional Outbox pattern closes.)
 */
@Component
public class KafkaEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KafkaEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(OutboundEvent event) {
        kafkaTemplate.send(event.topic(), event.key(), event.payload())
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Could not publish to {} (key={}): {}", event.topic(), event.key(), ex.getMessage());
                    } else {
                        log.info("Published {} to {} partition {} offset {}",
                                event.payload().getClass().getSimpleName(), event.topic(),
                                result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
                    }
                });
    }
}
