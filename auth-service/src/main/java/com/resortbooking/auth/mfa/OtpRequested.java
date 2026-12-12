package com.resortbooking.auth.mfa;

/** In-process event, sent to RabbitMQ only after the challenge is committed. Never log the code. */
public record OtpRequested(String email, String code, long expiresInMinutes) {
}
