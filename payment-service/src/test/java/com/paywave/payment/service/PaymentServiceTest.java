package com.paywave.payment.service;

import com.paywave.common.events.PaymentCompletedEvent;
import com.paywave.common.events.PaymentFailedEvent;
import com.paywave.common.events.Topics;
import com.paywave.payment.dto.CreatePaymentRequest;
import com.paywave.payment.dto.PaymentResponse;
import com.paywave.payment.entity.BillType;
import com.paywave.payment.entity.Payment;
import com.paywave.payment.entity.PaymentStatus;
import com.paywave.payment.messaging.OutboundEvent;
import com.paywave.payment.repository.PaymentRepository;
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

class PaymentServiceTest {

    private PaymentRepository payments;
    private ApplicationEventPublisher publisher;
    private PaymentService service;

    private final CreatePaymentRequest request =
            new CreatePaymentRequest("Airtel", BillType.MOBILE_RECHARGE, "9876543210", new BigDecimal("299.00"));

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepository.class);
        publisher = mock(ApplicationEventPublisher.class);
        service = new PaymentService(payments, publisher);
        when(payments.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void newPaymentIsPendingAndRaisesInitiatedEventKeyedByUser() {
        PaymentResponse response = service.create(5L, request, null);

        assertThat(response.status()).isEqualTo("PENDING");
        ArgumentCaptor<OutboundEvent> captor = ArgumentCaptor.forClass(OutboundEvent.class);
        verify(publisher).publishEvent(captor.capture());
        assertThat(captor.getValue().topic()).isEqualTo(Topics.PAYMENT_INITIATED);
        assertThat(captor.getValue().key()).isEqualTo("5");
    }

    @Test
    void sameIdempotencyKeyReturnsFirstPaymentWithoutNewEvent() {
        Payment first = new Payment("p-1", 5L, "Airtel", BillType.MOBILE_RECHARGE, "9876543210",
                new BigDecimal("299.00"), "key-abc");
        when(payments.findByUserIdAndIdempotencyKey(5L, "key-abc")).thenReturn(Optional.of(first));

        PaymentResponse response = service.create(5L, request, "key-abc");

        assertThat(response.id()).isEqualTo("p-1");
        verify(payments, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void settledPaymentIgnoresALateOppositeEvent() {
        Payment payment = new Payment("p-2", 5L, "Airtel", BillType.MOBILE_RECHARGE, "9876543210",
                new BigDecimal("299.00"), null);
        when(payments.findById("p-2")).thenReturn(Optional.of(payment));

        service.handleCompleted(new PaymentCompletedEvent("e1", "p-2", 5L, "Airtel",
                new BigDecimal("299.00"), new BigDecimal("701.00"), Instant.now()));
        service.handleFailed(new PaymentFailedEvent("e2", "p-2", 5L, "Airtel",
                new BigDecimal("299.00"), "late duplicate", Instant.now()));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(payment.getFailureReason()).isNull();
    }
}
