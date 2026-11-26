package com.petcare.gateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationFilterTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes-long";

    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(new JwtUtil(SECRET));

    /** Captures the exchange that would be forwarded downstream (null = request was blocked). */
    private final AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
    private final GatewayFilterChain chain = ex -> {
        forwarded.set(ex);
        return Mono.empty();
    };

    private String token(String secret, long ttlMillis) {
        return Jwts.builder().subject("42").claim("email", "a@b.com").claim("role", "OWNER")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + ttlMillis))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private MockServerWebExchange run(MockServerHttpRequest request) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        filter.filter(exchange, chain).block();
        return exchange;
    }

    @Test
    void publicLoginPathPassesWithoutToken() {
        run(MockServerHttpRequest.post("/api/auth/login").build());
        assertThat(forwarded.get()).isNotNull();
    }

    @Test
    void protectedPathWithoutTokenIs401AndNotForwarded() {
        MockServerWebExchange ex = run(MockServerHttpRequest.get("/api/bookings").build());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(forwarded.get()).isNull();
    }

    @Test
    void tokenSignedWithWrongSecretIsRejected() {
        String forged = token("another-secret-key-that-is-at-least-32-bytes", 60_000);
        MockServerWebExchange ex = run(MockServerHttpRequest.get("/api/pets")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + forged).build());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(forwarded.get()).isNull();
    }

    @Test
    void expiredTokenIsRejected() {
        MockServerWebExchange ex = run(MockServerHttpRequest.get("/api/pets")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(SECRET, -1000)).build());
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void validTokenIsForwardedWithIdentityHeaders() {
        run(MockServerHttpRequest.get("/api/pets")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(SECRET, 60_000)).build());

        HttpHeaders downstream = forwarded.get().getRequest().getHeaders();
        assertThat(downstream.getFirst("X-User-Id")).isEqualTo("42");
        assertThat(downstream.getFirst("X-User-Role")).isEqualTo("OWNER");
        assertThat(downstream.getFirst("X-User-Email")).isEqualTo("a@b.com");
    }

    @Test
    void spoofedIdentityHeadersAreReplaced() {
        run(MockServerHttpRequest.get("/api/pets")
                .header("X-User-Id", "1").header("X-User-Role", "ADMIN")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(SECRET, 60_000)).build());

        HttpHeaders downstream = forwarded.get().getRequest().getHeaders();
        assertThat(downstream.get("X-User-Id")).containsExactly("42");
        assertThat(downstream.get("X-User-Role")).containsExactly("OWNER");
    }

    @Test
    void spoofedHeadersAreStrippedEvenOnPublicPaths() {
        run(MockServerHttpRequest.post("/api/auth/login").header("X-User-Role", "ADMIN").build());
        assertThat(forwarded.get().getRequest().getHeaders().containsKey("X-User-Role")).isFalse();
    }
}
