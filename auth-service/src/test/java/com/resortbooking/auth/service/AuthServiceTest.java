package com.resortbooking.auth.service;

import com.resortbooking.auth.mfa.MfaService;
import com.resortbooking.auth.security.JwtService;
import com.resortbooking.auth.user.Role;
import com.resortbooking.auth.user.User;
import com.resortbooking.auth.user.UserRepository;
import com.resortbooking.auth.web.AuthResponse;
import com.resortbooking.auth.web.LoginRequest;
import com.resortbooking.auth.web.MfaSettingsRequest;
import com.resortbooking.auth.web.MfaVerifyRequest;
import com.resortbooking.auth.web.RegisterRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository users;
    @Mock
    private MfaService mfaService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = new JwtService("test-secret-test-secret-test-secret-1234", 60);
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, encoder, jwtService, mfaService);
    }

    @Test
    void registerCreatesGuestWithHashedPasswordAndNormalizedEmail() {
        when(users.existsByEmail("new@example.com")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
            return u;
        });

        AuthResponse response = service.register(new RegisterRequest("  New@Example.com ", "Password123", "New Guest"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertEquals("new@example.com", saved.getValue().getEmail());
        assertEquals(Role.GUEST, saved.getValue().getRole());
        assertNotEquals("Password123", saved.getValue().getPasswordHash());
        assertTrue(encoder.matches("Password123", saved.getValue().getPasswordHash()));
        assertEquals("GUEST", response.role());
        assertEquals("Bearer", response.tokenType());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmail("dup@example.com")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.register(new RegisterRequest("dup@example.com", "Password123", "Dup")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(users, never()).save(any());
    }

    @Test
    void loginReturnsTokenForValidCredentials() {
        User user = existingUser("guest@example.com", "Password123");
        when(users.findByEmail("guest@example.com")).thenReturn(Optional.of(user));

        AuthResponse response = service.login(new LoginRequest("Guest@Example.com", "Password123"));

        assertEquals("guest@example.com", response.email());
        assertEquals(jwtService.parse(response.accessToken()).getSubject(), user.getId().toString());
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = existingUser("guest@example.com", "Password123");
        when(users.findByEmail("guest@example.com")).thenReturn(Optional.of(user));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.login(new LoginRequest("guest@example.com", "wrong-password")));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void loginRejectsUnknownEmail() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.login(new LoginRequest("nobody@example.com", "whatever123")));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void loginWithMfaEnabledReturnsChallengeAndNoToken() {
        User user = existingUser("guest@example.com", "Password123");
        user.setMfaEnabled(true);
        UUID challengeId = UUID.randomUUID();
        when(users.findByEmail("guest@example.com")).thenReturn(Optional.of(user));
        when(mfaService.startChallenge(user)).thenReturn(challengeId);

        AuthResponse response = service.login(new LoginRequest("guest@example.com", "Password123"));

        assertTrue(response.mfaRequired());
        assertEquals(challengeId, response.challengeId());
        assertNull(response.accessToken());
    }

    @Test
    void wrongPasswordNeverStartsAChallenge() {
        User user = existingUser("guest@example.com", "Password123");
        user.setMfaEnabled(true);
        when(users.findByEmail("guest@example.com")).thenReturn(Optional.of(user));

        assertThrows(ResponseStatusException.class,
                () -> service.login(new LoginRequest("guest@example.com", "wrong-password")));

        verify(mfaService, never()).startChallenge(any());
    }

    @Test
    void verifyMfaIssuesTokenForTheChallengeOwner() {
        User user = existingUser("guest@example.com", "Password123");
        UUID challengeId = UUID.randomUUID();
        when(mfaService.verify(challengeId, "123456")).thenReturn(user);

        AuthResponse response = service.verifyMfa(new MfaVerifyRequest(challengeId, "123456"));

        assertFalse(response.mfaRequired());
        assertEquals(user.getId().toString(), jwtService.parse(response.accessToken()).getSubject());
    }

    @Test
    void enablingMfaRequiresCurrentPassword() {
        User user = existingUser("guest@example.com", "Password123");
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.setMfa(user.getId(), new MfaSettingsRequest(true, "wrong-password")));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        assertFalse(user.isMfaEnabled());
        verify(users, never()).save(any());
    }

    @Test
    void enablingMfaWithCorrectPasswordSavesTheFlag() {
        User user = existingUser("guest@example.com", "Password123");
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertTrue(service.setMfa(user.getId(), new MfaSettingsRequest(true, "Password123")).mfaEnabled());

        verify(users).save(user);
    }

    private User existingUser(String email, String rawPassword) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail(email);
        user.setFullName("Guest");
        user.setRole(Role.GUEST);
        user.setPasswordHash(encoder.encode(rawPassword));
        return user;
    }
}
