package com.resortbooking.auth.security;

import com.resortbooking.auth.user.Role;
import com.resortbooking.auth.user.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-1234";

    private User user() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail("guest@example.com");
        user.setRole(Role.GUEST);
        return user;
    }

    @Test
    void tokenRoundTripKeepsSubjectAndRole() {
        JwtService service = new JwtService(SECRET, 60);
        User user = user();

        Claims claims = service.parse(service.generateToken(user));

        assertEquals(user.getId().toString(), claims.getSubject());
        assertEquals("GUEST", claims.get("role", String.class));
        assertEquals("guest@example.com", claims.get("email", String.class));
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        JwtService issuer = new JwtService(SECRET, 60);
        JwtService other = new JwtService("another-secret-another-secret-1234567", 60);

        String token = issuer.generateToken(user());

        assertThrows(JwtException.class, () -> other.parse(token));
    }

    @Test
    void expiresInSecondsMatchesConfiguration() {
        assertEquals(3600, new JwtService(SECRET, 60).expiresInSeconds());
    }
}
