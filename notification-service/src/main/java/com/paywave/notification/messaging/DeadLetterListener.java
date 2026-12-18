package com.paywave.notification.messaging;

import com.paywave.common.events.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/**
 * Watches the dead-letter topic. In production this would raise an alert, and an operator would
 * fix the cause and replay the message. Here we just log what failed and why.
 */
@Component
public class DeadLetterListener {

    private static final Logger log = LoggerFactory.getLogger(DeadLetterListener.class);

    @KafkaListener(topics = Topics.PAYMENT_COMPLETED + Topics.DLT_SUFFIX, groupId = "notification-dlt-monitor")
    public void onDeadLetter(ConsumerRecord<String, Object> record,
                             @Header(name = KafkaHeaders.DLT_EXCEPTION_MESSAGE, required = false) String error) {
        log.error("DEAD LETTER on {} (key={}): {} | value={}", record.topic(), record.key(), error, record.value());
    }
}
