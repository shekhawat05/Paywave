package com.paywave.payment.messaging;

import com.paywave.common.events.PaymentCompletedEvent;
import com.paywave.common.events.PaymentFailedEvent;
import com.paywave.common.events.Topics;
import com.paywave.payment.service.PaymentService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Listens for wallet-service's verdict and settles the payment. Listeners stay thin; logic lives in the service. */
@Component
public class PaymentResultListener {

    private final PaymentService paymentService;

    public PaymentResultListener(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @KafkaListener(topics = Topics.PAYMENT_COMPLETED)
    public void onCompleted(PaymentCompletedEvent event) {
        paymentService.handleCompleted(event);
    }

    @KafkaListener(topics = Topics.PAYMENT_FAILED)
    public void onFailed(PaymentFailedEvent event) {
        paymentService.handleFailed(event);
    }
}
