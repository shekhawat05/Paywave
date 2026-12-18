package com.paywave.wallet.config;

import com.paywave.common.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    /**
     * What happens when a listener throws:
     * retry the same record 2 more times, 1 second apart; if it still fails, publish it to "<topic>.DLT"
     * and move on, so one bad message cannot block the whole partition.
     * Deserialization errors (garbage JSON) are not retried at all - they go straight to the DLT.
     * Spring Boot plugs this bean into every @KafkaListener automatically.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, Object> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                // partition -1 = let Kafka pick, so the DLT does not need as many partitions as the source topic
                (record, ex) -> new TopicPartition(record.topic() + Topics.DLT_SUFFIX, -1));
        return new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 2L));
    }

    /** Result topic: debit went through. */
    @Bean
    public NewTopic paymentCompletedTopic() {
        return TopicBuilder.name(Topics.PAYMENT_COMPLETED).partitions(3).replicas(1).build();
    }
    /** Result topic: debit refused. */
    @Bean
    public NewTopic paymentFailedTopic() {
        return TopicBuilder.name(Topics.PAYMENT_FAILED).partitions(3).replicas(1).build();
    }}
