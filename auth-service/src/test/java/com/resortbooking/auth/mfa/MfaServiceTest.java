package com.resortbooking.auth.mfa;

import com.resortbooking.auth.user.User;
import com.resortbooking.auth.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MfaServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-10T08:00:00Z");

    @Mock
    private MfaChallengeRepository challenges;
    @Mock
    private UserRepository users;
    @Mock
    private ApplicationEventPublisher publisher;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private MfaService service;
    private final User user = new User();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new MfaService(challenges, users, encoder, publisher, clock, 5, 3);
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("guest@example.com");
    }

    private MfaChallenge challenge(String code, Instant expiresAt) {
        MfaChallenge c = new MfaChallenge(userId, encoder.encode(code), expiresAt);
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        return c;
    }

    private void assertUnauthorized(Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void startChallengeStoresOnlyAHashAndPublishesTheCode() {
        when(challenges.save(any(MfaChallenge.class))).thenAnswer(inv -> {
            MfaChallenge c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
            return c;
        });

        UUID id = service.startChallenge(user);

        ArgumentCaptor<MfaChallenge> saved = ArgumentCaptor.forClass(MfaChallenge.class);
        verify(challenges).save(saved.capture());
        ArgumentCaptor<OtpRequested> event = ArgumentCaptor.forClass(OtpRequested.class);
        verify(publisher).publishEvent(event.capture());
        String code = event.getValue().code();
        assertTrue(code.matches("\\d{6}"));
        assertNotEquals(code, saved.getValue().getCodeHash());
        assertTrue(encoder.matches(code, saved.getValue().getCodeHash()));
        assertEquals("guest@example.com", event.getValue().email());
        assertEquals(NOW.plusSeconds(300), saved.getValue().getExpiresAt());
        assertEquals(saved.getValue().getId(), id);
        verify(challenges).deleteByUserId(userId);
    }

    @Test
    void correctCodeReturnsUserAndConsumesChallenge() {
        MfaChallenge c = challenge("123456", NOW.plusSeconds(60));
        when(challenges.findForUpdate(c.getId())).thenReturn(Optional.of(c));
        when(users.findById(userId)).thenReturn(Optional.of(user));

        assertSame(user, service.verify(c.getId(), "123456"));

        verify(challenges).delete(c);
    }

    @Test
    void wrongCodeIsCountedAndRejected() {
        MfaChallenge c = challenge("123456", NOW.plusSeconds(60));
        when(challenges.findForUpdate(c.getId())).thenReturn(Optional.of(c));

        assertUnauthorized(() -> service.verify(c.getId(), "000000"));

        assertEquals(1, c.getAttempts());
        verify(challenges, never()).delete(any(MfaChallenge.class));
    }

    @Test
    void correctCodeIsRejectedAfterTooManyWrongAttempts() {
        MfaChallenge c = challenge("123456", NOW.plusSeconds(60));
        c.incrementAttempts();
        c.incrementAttempts();
        c.incrementAttempts();
        when(challenges.findForUpdate(c.getId())).thenReturn(Optional.of(c));

        assertUnauthorized(() -> service.verify(c.getId(), "123456"));

        verify(challenges).delete(c);
        verify(users, never()).findById(any());
    }

    @Test
    void expiredCodeIsRejected() {
        MfaChallenge c = challenge("123456", NOW.minusSeconds(1));
        when(challenges.findForUpdate(c.getId())).thenReturn(Optional.of(c));

        assertUnauthorized(() -> service.verify(c.getId(), "123456"));

        verify(challenges).delete(c);
    }

    @Test
    void unknownChallengeIsRejectedWithTheSameError() {
        UUID id = UUID.randomUUID();
        when(challenges.findForUpdate(id)).thenReturn(Optional.empty());

        assertUnauthorized(() -> service.verify(id, "123456"));
    }
}
