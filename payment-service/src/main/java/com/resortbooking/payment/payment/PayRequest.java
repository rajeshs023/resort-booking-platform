package com.resortbooking.payment.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record PayRequest(
        @NotNull UUID bookingId,
        @NotBlank @Pattern(regexp = "[0-9 ]{12,23}", message = "must be a card number") String cardNumber) {
}
