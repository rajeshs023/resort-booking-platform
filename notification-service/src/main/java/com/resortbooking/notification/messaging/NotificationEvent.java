package com.resortbooking.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Union of the fields of the booking.* and payment.* messages; missing fields are null. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NotificationEvent(
        UUID bookingId,
        String email,
        LocalDate checkIn,
        LocalDate checkOut,
        BigDecimal totalPrice,
        BigDecimal amount,
        String status,
        String reason,
        String code,
        Long expiresInMinutes) {
}
