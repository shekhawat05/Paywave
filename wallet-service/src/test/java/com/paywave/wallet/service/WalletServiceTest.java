package com.paywave.wallet.service;

import com.paywave.common.events.PaymentCompletedEvent;
import com.paywave.common.events.PaymentFailedEvent;
import com.paywave.common.events.PaymentInitiatedEvent;
import com.paywave.common.events.Topics;
import com.paywave.wallet.entity.Wallet;
import com.paywave.wallet.entity.WalletTransaction;
import com.paywave.wallet.messaging.OutboundEvent;
import com.paywave.wallet.repository.ProcessedEventRepository;
import com.paywave.wallet.repository.WalletRepository;
import com.paywave.wallet.repository.WalletTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Plain unit test: no Spring context, no Kafka, no DB. Repositories and the publisher are mocks. */
class WalletServiceTest {

    private WalletRepository wallets;
    private WalletTransactionRepository transactions;
    private ProcessedEventRepository processedEvents;
    private ApplicationEventPublisher publisher;
    private WalletService service;

    @BeforeEach
    void setUp() {
        wallets = mock(WalletRepository.class);
        transactions = mock(WalletTransactionRepository.class);
        processedEvents = mock(ProcessedEventRepository.class);
        publisher = mock(ApplicationEventPublisher.class);
        service = new WalletService(wallets, transactions, processedEvents, publisher, new BigDecimal("1000.00"));
    }

    @Test
    void debitsWalletAndPublishesCompletedWhenBalanceIsEnough() {
        Wallet wallet = new Wallet(7L, new BigDecimal("1000.00"));
        when(processedEvents.existsById("evt-1")).thenReturn(false);
        when(wallets.findByUserId(7L)).thenReturn(Optional.of(wallet));

        service.processPayment(payment("evt-1", 7L, "450.00"));

        assertThat(wallet.getBalance()).isEqualByComparingTo("550.00");
        verify(transactions).save(any(WalletTransaction.class));
        OutboundEvent sent = captureSent();
        assertThat(sent.topic()).isEqualTo(Topics.PAYMENT_COMPLETED);
        assertThat(sent.key()).isEqualTo("7");
        assertThat(((PaymentCompletedEvent) sent.payload()).balanceAfter()).isEqualByComparingTo("550.00");
    }

    @Test
    void refusesAndPublishesFailedWhenBalanceIsTooLow() {
        Wallet wallet = new Wallet(7L, new BigDecimal("100.00"));
        when(processedEvents.existsById("evt-2")).thenReturn(false);
        when(wallets.findByUserId(7L)).thenReturn(Optional.of(wallet));

        service.processPayment(payment("evt-2", 7L, "450.00"));

        assertThat(wallet.getBalance()).isEqualByComparingTo("100.00");
        verify(transactions, never()).save(any());
        OutboundEvent sent = captureSent();
        assertThat(sent.topic()).isEqualTo(Topics.PAYMENT_FAILED);
        assertThat(((PaymentFailedEvent) sent.payload()).reason()).startsWith("Insufficient balance");
    }

    @Test
    void duplicateEventIsIgnored() {
        when(processedEvents.existsById("evt-3")).thenReturn(true);

        service.processPayment(payment("evt-3", 7L, "10.00"));

        verifyNoInteractions(wallets, transactions, publisher);
    }

    private OutboundEvent captureSent() {
        ArgumentCaptor<OutboundEvent> captor = ArgumentCaptor.forClass(OutboundEvent.class);
        verify(publisher).publishEvent(captor.capture());
        return captor.getValue();
    }

    private static PaymentInitiatedEvent payment(String eventId, Long userId, String amount) {
        return new PaymentInitiatedEvent(eventId, "pay-" + eventId, userId, "MSEB Electricity", "ELECTRICITY",
                "CN-1234", new BigDecimal(amount), Instant.now());
    }
}
