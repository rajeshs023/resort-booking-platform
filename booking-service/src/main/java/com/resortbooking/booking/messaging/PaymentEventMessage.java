package com.resortbooking.booking.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

/** Shape of the payment.succeeded / payment.failed messages that booking-service reads. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PaymentEventMessage(
        UUID paymentId,
        UUID bookingId,
        BigDecimal amount,
        String status,
        String reason) {
}
