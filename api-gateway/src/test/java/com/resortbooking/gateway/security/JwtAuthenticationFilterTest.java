package com.resortbooking.gateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class JwtAuthenticationFilterTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-1234";
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(SECRET);

    private String token(String role) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject("user-1")
                .claim("role", role)
                .claim("email", "guest@example.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key)
                .compact();
    }

    private MockServerWebExchange exchange(MockServerHttpRequest.BaseBuilder<?> builder) {
        return MockServerWebExchange.from(builder);
    }

    @Test
    void publicAuthRouteIsForwardedWithoutToken() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.post("/api/auth/login"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = e -> {
            forwarded.set(e);
            return Mono.empty();
        };

        filter.filter(ex, chain).block();

        assertNotNull(forwarded.get());
    }

    @Test
    void protectedRouteWithoutTokenIsRejected() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.post("/api/rooms"));
        GatewayFilterChain chain = e -> Mono.empty();

        filter.filter(ex, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getResponse().getStatusCode());
    }

    @Test
    void nonAdminCannotWriteRooms() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.post("/api/rooms")
                .header("Authorization", "Bearer " + token("GUEST")));
        GatewayFilterChain chain = e -> Mono.empty();

        filter.filter(ex, chain).block();

        assertEquals(HttpStatus.FORBIDDEN, ex.getResponse().getStatusCode());
    }

    @Test
    void roomAvailabilityIsPublicButBookingListsAreNot() {
        MockServerWebExchange open = exchange(MockServerHttpRequest.get("/api/bookings/unavailable-rooms"));
        boolean[] forwarded = {false};
        filter.filter(open, e -> {
            forwarded[0] = true;
            return Mono.empty();
        }).block();
        assertEquals(true, forwarded[0]);

        MockServerWebExchange closed = exchange(MockServerHttpRequest.get("/api/bookings/my"));
        filter.filter(closed, e -> Mono.empty()).block();
        assertEquals(HttpStatus.UNAUTHORIZED, closed.getResponse().getStatusCode());
    }

    @Test
    void adminRoomListingNeedsAToken() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.get("/api/rooms/admin"));

        filter.filter(ex, e -> Mono.empty()).block();

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getResponse().getStatusCode());
    }

    @Test
    void adminRoomListingIsForbiddenForGuests() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.get("/api/rooms/admin")
                .header("Authorization", "Bearer " + token("GUEST")));

        filter.filter(ex, e -> Mono.empty()).block();

        assertEquals(HttpStatus.FORBIDDEN, ex.getResponse().getStatusCode());
    }

    @Test
    void adminCanReadAdminRoomListing() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.get("/api/rooms/admin")
                .header("Authorization", "Bearer " + token("ADMIN")));
        boolean[] forwarded = {false};

        filter.filter(ex, e -> {
            forwarded[0] = true;
            return Mono.empty();
        }).block();

        assertEquals(true, forwarded[0]);
    }

    @Test
    void adminRequestForwardsIdentityHeadersAndStripsSpoofedOnes() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.post("/api/rooms")
                .header("Authorization", "Bearer " + token("ADMIN"))
                .header("X-User-Roles", "SPOOFED"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = e -> {
            forwarded.set(e);
            return Mono.empty();
        };

        filter.filter(ex, chain).block();

        assertNotNull(forwarded.get());
        assertEquals("ADMIN", forwarded.get().getRequest().getHeaders().getFirst("X-User-Roles"));
        assertEquals("user-1", forwarded.get().getRequest().getHeaders().getFirst("X-User-Id"));
    }

    @Test
    void publicGetOnRoomsStripsSpoofedHeaders() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.get("/api/rooms")
                .header("X-User-Id", "spoofed"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = e -> {
            forwarded.set(e);
            return Mono.empty();
        };

        filter.filter(ex, chain).block();

        assertNotNull(forwarded.get());
        assertNull(forwarded.get().getRequest().getHeaders().getFirst("X-User-Id"));
    }

    @Test
    void bookingsWithoutTokenAreRejected() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.get("/api/bookings/my"));
        GatewayFilterChain chain = e -> Mono.empty();

        filter.filter(ex, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getResponse().getStatusCode());
    }

    @Test
    void guestCanCallBookingsAndIdentityIsForwarded() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.post("/api/bookings")
                .header("Authorization", "Bearer " + token("GUEST")));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = e -> {
            forwarded.set(e);
            return Mono.empty();
        };

        filter.filter(ex, chain).block();

        assertNotNull(forwarded.get());
        assertEquals("GUEST", forwarded.get().getRequest().getHeaders().getFirst("X-User-Roles"));
        assertEquals("user-1", forwarded.get().getRequest().getHeaders().getFirst("X-User-Id"));
        assertEquals("guest@example.com", forwarded.get().getRequest().getHeaders().getFirst("X-User-Email"));
    }

    @Test
    void paymentsRequireTokenAndSpoofedEmailHeaderIsStripped() {
        MockServerWebExchange anonymous = exchange(MockServerHttpRequest.post("/api/payments"));
        filter.filter(anonymous, e -> Mono.empty()).block();
        assertEquals(HttpStatus.UNAUTHORIZED, anonymous.getResponse().getStatusCode());

        MockServerWebExchange spoofed = exchange(MockServerHttpRequest.get("/api/auth/me")
                .header("X-User-Email", "attacker@example.com"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        filter.filter(spoofed, e -> {
            forwarded.set(e);
            return Mono.empty();
        }).block();
        assertNull(forwarded.get().getRequest().getHeaders().getFirst("X-User-Email"));
    }

    @Test
    void mfaSettingsRequireTokenAndForwardIdentity() {
        MockServerWebExchange anonymous = exchange(MockServerHttpRequest.post("/api/auth/mfa/settings"));
        filter.filter(anonymous, e -> Mono.empty()).block();
        assertEquals(HttpStatus.UNAUTHORIZED, anonymous.getResponse().getStatusCode());

        MockServerWebExchange authed = exchange(MockServerHttpRequest.post("/api/auth/mfa/settings")
                .header("Authorization", "Bearer " + token("GUEST")));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        filter.filter(authed, e -> {
            forwarded.set(e);
            return Mono.empty();
        }).block();
        assertEquals("user-1", forwarded.get().getRequest().getHeaders().getFirst("X-User-Id"));
    }

    @Test
    void mfaVerifyIsPublic() {
        MockServerWebExchange ex = exchange(MockServerHttpRequest.post("/api/auth/mfa/verify"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        filter.filter(ex, e -> {
            forwarded.set(e);
            return Mono.empty();
        }).block();
        assertNotNull(forwarded.get());
    }
}
