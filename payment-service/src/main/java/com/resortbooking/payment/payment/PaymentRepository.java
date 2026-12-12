package com.resortbooking.payment.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    boolean existsByBookingIdAndStatus(UUID bookingId, PaymentStatus status);

    List<Payment> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
