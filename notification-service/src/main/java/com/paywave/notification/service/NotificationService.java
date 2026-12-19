package com.paywave.notification.service;

import com.paywave.common.events.PaymentCompletedEvent;
import com.paywave.common.events.PaymentFailedEvent;
import com.paywave.common.events.UserRegisteredEvent;
import com.paywave.notification.dto.NotificationResponse;
import com.paywave.notification.entity.Channel;
import com.paywave.notification.entity.Notification;
import com.paywave.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * In a real system this would call an email provider or an SMS gateway.
 * Here we store the message and log it, which is enough to see the event flow end to end.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final String poisonBiller;

    public NotificationService(NotificationRepository notifications,
                               @Value("${notification.poison-biller:}") String poisonBiller) {
        this.notifications = notifications;
        this.poisonBiller = poisonBiller;
    }

    @Transactional
    public void welcome(UserRegisteredEvent e) {
        send(e.eventId(), e.userId(), Channel.EMAIL, "Welcome to PayWave",
                "Hi " + e.fullName() + ", Welcome aboard! Your PayWave wallet is ready.");
    }

    @Transactional
    public void paymentSucceeded(PaymentCompletedEvent e) {
        if (!poisonBiller.isBlank() && poisonBiller.equals(e.billerName())) {
            // Demo only: simulate the SMS gateway being down for this biller, to show retries + DLT
            throw new IllegalStateException("SMS gateway unavailable (demo failure)");
        }
        send(e.eventId(), e.userId(), Channel.SMS, "Payment successful",
                "Rs " + e.amount() + " paid to " + e.billerName() + ". Wallet balance: Rs " + e.balanceAfter()
                        + ". Ref " + e.paymentId());
    }

    @Transactional
    public void paymentFailed(PaymentFailedEvent e) {
        send(e.eventId(), e.userId(), Channel.SMS, "Payment failed",
                "Your payment of Rs " + e.amount() + " to " + e.billerName() + " failed: " + e.reason()
                        + ". Ref " + e.paymentId());
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> forUser(Long userId) {
        return notifications.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(NotificationResponse::from).toList();
    }

    private void send(String eventId, Long userId, Channel channel, String title, String message) {
        if (notifications.existsByEventId(eventId)) {
            log.info("Event {} already notified, skipping duplicate", eventId);
            return;
        }
        notifications.save(new Notification(eventId, userId, channel, title, message));
        log.info("[{}] to user {}: {} - {}", channel, userId, title, message);
    }
}
