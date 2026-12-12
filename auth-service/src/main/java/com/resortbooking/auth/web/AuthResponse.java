package com.resortbooking.auth.web;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * Either a token, or (when the user has two-factor login on) mfaRequired with a challengeId
 * that must be completed through POST /api/auth/mfa/verify.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthResponse(
        String accessToken,
        String tokenType,
        Long expiresInSeconds,
        String email,
        String role,
        boolean mfaRequired,
        UUID challengeId) {

    public static AuthResponse token(String accessToken, long expiresInSeconds, String email, String role) {
        return new AuthResponse(accessToken, "Bearer", expiresInSeconds, email, role, false, null);
    }

    public static AuthResponse challenge(UUID challengeId, String email) {
        return new AuthResponse(null, null, null, email, null, true, challengeId);
    }
}
