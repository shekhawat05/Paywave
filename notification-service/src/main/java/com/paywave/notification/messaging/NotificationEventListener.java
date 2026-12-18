package com.paywave.notification.messaging;

import com.paywave.common.events.PaymentCompletedEvent;
import com.paywave.common.events.PaymentFailedEvent;
import com.paywave.common.events.Topics;
import com.paywave.common.events.UserRegisteredEvent;
import com.paywave.notification.service.NotificationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Same topics as payment-service listens to, but a different consumer group (notification-service),
 * so both services receive every event. That is Kafka's publish/subscribe in one line of config.
 */
@Component
public class NotificationEventListener {

    private final NotificationService notificationService;

    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = Topics.USER_REGISTERED)
    public void onUserRegistered(UserRegisteredEvent event) {
        notificationService.welcome(event);
    }

    @KafkaListener(topics = Topics.PAYMENT_COMPLETED)
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        notificationService.paymentSucceeded(event);
    }

    @KafkaListener(topics = Topics.PAYMENT_FAILED)
    public void onPaymentFailed(PaymentFailedEvent event) {
        notificationService.paymentFailed(event);
    }
}
