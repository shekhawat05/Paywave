package com.paywave.payment.repository;

import com.paywave.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, String> {

    List<Payment> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Payment> findByIdAndUserId(String id, Long userId);

    Optional<Payment> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
