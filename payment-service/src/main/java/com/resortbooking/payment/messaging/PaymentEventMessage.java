package com.resortbooking.payment.messaging;

import com.resortbooking.payment.payment.Payment;

import java.math.BigDecimal;
import java.util.UUID;

/** Published as payment.succeeded or payment.failed. */
public record PaymentEventMessage(
        UUID paymentId,
        UUID bookingId,
        UUID userId,
        String email,
        BigDecimal amount,
        String status,
        String reason) {

    public static PaymentEventMessage from(Payment p, String email) {
        return new PaymentEventMessage(p.getId(), p.getBookingId(), p.getUserId(), email,
                p.getAmount(), p.getStatus().name(), p.getFailureReason());
    }
}
