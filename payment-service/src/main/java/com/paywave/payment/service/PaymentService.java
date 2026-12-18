package com.paywave.payment.service;

import com.paywave.common.events.PaymentCompletedEvent;
import com.paywave.common.events.PaymentFailedEvent;
import com.paywave.common.events.PaymentInitiatedEvent;
import com.paywave.common.events.Topics;
import com.paywave.payment.dto.CreatePaymentRequest;
import com.paywave.payment.dto.PaymentResponse;
import com.paywave.payment.entity.Payment;
import com.paywave.payment.exception.NotFoundException;
import com.paywave.payment.messaging.OutboundEvent;
import com.paywave.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Step 1 and step 3 of the payment saga:
 *   1. create the payment as PENDING and publish payment.initiated
 *   2. (wallet-service debits the wallet and publishes completed / failed)
 *   3. settle the payment as SUCCESS or FAILED
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final ApplicationEventPublisher events;

    public PaymentService(PaymentRepository payments, ApplicationEventPublisher events) {
        this.payments = payments;
        this.events = events;
    }

    @Transactional
    public PaymentResponse create(Long userId, CreatePaymentRequest request, String idempotencyKey) {
        // Same user + same key = the client is retrying. Return the first payment, do not create another.
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<Payment> existing = payments.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
            if (existing.isPresent()) {
                log.info("Idempotency key {} reused by user {}, returning payment {}",
                        idempotencyKey, userId, existing.get().getId());
                return PaymentResponse.from(existing.get());
            }
        }

        Payment payment = payments.save(new Payment(UUID.randomUUID().toString(), userId,
                request.billerName(), request.billType(), request.consumerNumber(), request.amount(),
                blankToNull(idempotencyKey)));

        PaymentInitiatedEvent event = new PaymentInitiatedEvent(UUID.randomUUID().toString(), payment.getId(),
                userId, payment.getBillerName(), payment.getBillType().name(), payment.getConsumerNumber(),
                payment.getAmount(), Instant.now());
        // Key = userId: one user's payments stay on one partition, in order, so their wallet is never
        // debited by two consumers at the same time.
        events.publishEvent(new OutboundEvent(Topics.PAYMENT_INITIATED, String.valueOf(userId), event));

        return PaymentResponse.from(payment);
    }

    @Transactional
    public void handleCompleted(PaymentCompletedEvent event) {
        Payment payment = find(event.paymentId());
        if (payment.markSuccess()) {
            log.info("Payment {} SUCCESS", payment.getId());
        } else {
            log.info("Payment {} already {}, ignoring duplicate event", payment.getId(), payment.getStatus());
        }
    }

    @Transactional
    public void handleFailed(PaymentFailedEvent event) {
        Payment payment = find(event.paymentId());
        if (payment.markFailed(event.reason())) {
            log.info("Payment {} FAILED: {}", payment.getId(), event.reason());
        } else {
            log.info("Payment {} already {}, ignoring duplicate event", payment.getId(), payment.getStatus());
        }
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> listForUser(Long userId) {
        return payments.findByUserIdOrderByCreatedAtDesc(userId).stream().map(PaymentResponse::from).toList();
    }

    /** Looks up by id AND owner, so one user can never read another user's payment. */
    @Transactional(readOnly = true)
    public PaymentResponse getForUser(String paymentId, Long userId) {
        return payments.findByIdAndUserId(paymentId, userId)
                .map(PaymentResponse::from)
                .orElseThrow(() -> new NotFoundException("Payment not found: " + paymentId));
    }

    private Payment find(String paymentId) {
        return payments.findById(paymentId)
                .orElseThrow(() -> new NotFoundException("Payment not found: " + paymentId));
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}
