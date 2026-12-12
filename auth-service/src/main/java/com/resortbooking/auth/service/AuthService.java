package com.resortbooking.auth.service;

import com.resortbooking.auth.mfa.MfaService;
import com.resortbooking.auth.security.JwtService;
import com.resortbooking.auth.user.Role;
import com.resortbooking.auth.user.User;
import com.resortbooking.auth.user.UserRepository;
import com.resortbooking.auth.web.AuthResponse;
import com.resortbooking.auth.web.LoginRequest;
import com.resortbooking.auth.web.MfaSettingsRequest;
import com.resortbooking.auth.web.MfaSettingsResponse;
import com.resortbooking.auth.web.MfaVerifyRequest;
import com.resortbooking.auth.web.RegisterRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MfaService mfaService;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder,
                       JwtService jwtService, MfaService mfaService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mfaService = mfaService;
    }

    /** Public registration always creates a GUEST. Staff/admin accounts are created by an admin. */
    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.GUEST);
        User saved = users.save(user);
        return toResponse(saved);
    }

    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmail(normalize(request.email()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        if (user.isMfaEnabled()) {
            return AuthResponse.challenge(mfaService.startChallenge(user), user.getEmail());
        }
        return toResponse(user);
    }

    public AuthResponse verifyMfa(MfaVerifyRequest request) {
        return toResponse(mfaService.verify(request.challengeId(), request.code()));
    }

    /** Changing the second factor needs the current password, even with a valid token. */
    public MfaSettingsResponse setMfa(UUID userId, MfaSettingsRequest request) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown user"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        user.setMfaEnabled(request.enabled());
        users.save(user);
        return new MfaSettingsResponse(user.isMfaEnabled());
    }

    private AuthResponse toResponse(User user) {
        return AuthResponse.token(
                jwtService.generateToken(user),
                jwtService.expiresInSeconds(),
                user.getEmail(),
                user.getRole().name());
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
