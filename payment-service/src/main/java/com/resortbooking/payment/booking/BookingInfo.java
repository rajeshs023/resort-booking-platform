package com.resortbooking.payment.booking;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

/** The part of booking-service's response that payment-service needs. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BookingInfo(UUID id, UUID userId, BigDecimal totalPrice, String status) {
}
