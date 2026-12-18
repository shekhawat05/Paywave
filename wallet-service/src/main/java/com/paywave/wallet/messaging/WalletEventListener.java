package com.paywave.wallet.messaging;

import com.paywave.common.events.PaymentInitiatedEvent;
import com.paywave.common.events.Topics;
import com.paywave.common.events.UserRegisteredEvent;
import com.paywave.wallet.service.WalletService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class WalletEventListener {

    private final WalletService walletService;

    public WalletEventListener(WalletService walletService) {
        this.walletService = walletService;
    }

    @KafkaListener(topics = Topics.USER_REGISTERED)
    public void onUserRegistered(UserRegisteredEvent event) {
        walletService.openWallet(event);
    }

    /** concurrency = 3: three consumer threads, one per partition of payment.initiated. */
    @KafkaListener(topics = Topics.PAYMENT_INITIATED, concurrency = "3")
    public void onPaymentInitiated(PaymentInitiatedEvent event) {
        walletService.processPayment(event);
    }
}
