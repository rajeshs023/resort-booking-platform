package com.resortbooking.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Validates the JWT on every request except public routes, enforces ADMIN-only
 * write access on /api/rooms, and forwards the caller's identity to downstream
 * services in the X-User-Id, X-User-Email and X-User-Roles headers.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    static final String HEADER_USER_ID = "X-User-Id";
    static final String HEADER_USER_ROLES = "X-User-Roles";
    /** Read-only admin listing of every room, including inactive ones. */
    private static final String ADMIN_ROOMS_PATH = "/api/rooms/admin";
    static final String HEADER_USER_EMAIL = "X-User-Email";

    private final SecretKey key;

    public JwtAuthenticationFilter(@Value("${app.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        // Never trust identity headers sent by the client.
        ServerHttpRequest.Builder builder = request.mutate().headers(headers -> {
            headers.remove(HEADER_USER_ID);
            headers.remove(HEADER_USER_ROLES);
            headers.remove(HEADER_USER_EMAIL);
        });

        if (isPublic(path, method)) {
            return chain.filter(exchange.mutate().request(builder.build()).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return reject(exchange, HttpStatus.UNAUTHORIZED);
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(authHeader.substring(7))
                    .getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            return reject(exchange, HttpStatus.UNAUTHORIZED);
        }

        String role = claims.get("role", String.class);
        if (role == null) {
            return reject(exchange, HttpStatus.UNAUTHORIZED);
        }
        if (requiresAdmin(path, method) && !"ADMIN".equals(role)) {
            return reject(exchange, HttpStatus.FORBIDDEN);
        }

        builder.header(HEADER_USER_ID, claims.getSubject());
        builder.header(HEADER_USER_ROLES, role);
        String email = claims.get("email", String.class);
        if (email != null) {
            builder.header(HEADER_USER_EMAIL, email);
        }
        return chain.filter(exchange.mutate().request(builder.build()).build());
    }

    private boolean isPublic(String path, HttpMethod method) {
        // Changing two-factor settings needs a logged-in user, so it is not public.
        if (path.equals("/api/auth/mfa/settings")) {
            return false;
        }
        if (path.startsWith("/api/auth/") || path.startsWith("/actuator/health")) {
            return true;
        }
        if (path.startsWith(ADMIN_ROOMS_PATH)) {
            return false;
        }
        // Which rooms are taken for a date range is not personal data, so visitors can see it before signing in.
        if (HttpMethod.GET.equals(method) && path.equals("/api/bookings/unavailable-rooms")) {
            return true;
        }
        return HttpMethod.GET.equals(method) && path.startsWith("/api/rooms");
    }

    private boolean requiresAdmin(String path, HttpMethod method) {
        return path.startsWith("/api/rooms") && (!HttpMethod.GET.equals(method) || path.startsWith(ADMIN_ROOMS_PATH));
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status) {
        exchange.getResponse().setStatusCode(status);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
