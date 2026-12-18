package com.paywave.payment.controller;

import com.paywave.common.web.GatewayHeaders;
import com.paywave.payment.dto.CreatePaymentRequest;
import com.paywave.payment.dto.PaymentResponse;
import com.paywave.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /**
     * 202 Accepted, not 201: we have recorded the request, but the money moves asynchronously.
     * The client polls GET /api/payments/{id} until status is SUCCESS or FAILED.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public PaymentResponse create(@RequestHeader(GatewayHeaders.USER_ID) Long userId,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                  @Valid @RequestBody CreatePaymentRequest request) {
        return paymentService.create(userId, request, idempotencyKey);
    }

    @GetMapping
    public List<PaymentResponse> myPayments(@RequestHeader(GatewayHeaders.USER_ID) Long userId) {
        return paymentService.listForUser(userId);
    }

    @GetMapping("/{paymentId}")
    public PaymentResponse get(@RequestHeader(GatewayHeaders.USER_ID) Long userId,
                               @PathVariable String paymentId) {
        return paymentService.getForUser(paymentId, userId);
    }
}
