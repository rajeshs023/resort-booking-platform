package com.resortbooking.payment.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(UUID id, UUID bookingId, BigDecimal amount, PaymentStatus status,
                              String cardLast4, String failureReason, Instant createdAt) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getBookingId(), p.getAmount(), p.getStatus(),
                p.getCardLast4(), p.getFailureReason(), p.getCreatedAt());
    }
}
