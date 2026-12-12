package com.resortbooking.auth.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MfaSettingsRequest(
        @NotNull Boolean enabled,
        @NotBlank String password) {
}
