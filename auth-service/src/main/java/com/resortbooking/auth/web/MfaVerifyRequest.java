package com.resortbooking.auth.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record MfaVerifyRequest(
        @NotNull UUID challengeId,
        @NotNull @Pattern(regexp = "\\d{6}", message = "must be a 6-digit code") String code) {
}
