package com.resortbooking.auth.web;

import com.resortbooking.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    /** Returns a token, or mfaRequired + challengeId when the user has two-factor login enabled. */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Second step of login: exchanges the emailed 6-digit code for a token. */
    @PostMapping("/mfa/verify")
    public AuthResponse verifyMfa(@Valid @RequestBody MfaVerifyRequest request) {
        return authService.verifyMfa(request);
    }

    /** Turns two-factor login on or off. The gateway validates the JWT and sets X-User-Id. */
    @PostMapping("/mfa/settings")
    public MfaSettingsResponse mfaSettings(@RequestHeader("X-User-Id") UUID userId,
                                           @Valid @RequestBody MfaSettingsRequest request) {
        return authService.setMfa(userId, request);
    }
}
