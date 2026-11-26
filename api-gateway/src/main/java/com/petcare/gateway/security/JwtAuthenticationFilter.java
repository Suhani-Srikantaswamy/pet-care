package com.petcare.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * SECURITY: authentication is checked centrally at the gateway.
 * <ol>
 *   <li>Public paths (login/register, health, UI) pass through.</li>
 *   <li>Everything else needs "Authorization: Bearer &lt;jwt&gt;" - otherwise 401 and the request
 *       never reaches a downstream service.</li>
 *   <li>Identity headers sent by the client are stripped (anti-spoofing) and replaced with
 *       X-User-Id / X-User-Email / X-User-Role taken from the verified token.</li>
 * </ol>
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/**", "/actuator/**", "/fallback/**", "/", "/index.html", "/favicon.ico");

    private final JwtUtil jwtUtil;
    private final AntPathMatcher matcher = new AntPathMatcher();

    public JwtAuthenticationFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // strip any identity headers a client might try to forge
        ServerHttpRequest.Builder builder = request.mutate().headers(h -> {
            h.remove("X-User-Id");
            h.remove("X-User-Email");
            h.remove("X-User-Role");
        });

        if (request.getMethod() == HttpMethod.OPTIONS || isPublic(path)) {
            return chain.filter(exchange.mutate().request(builder.build()).build());
        }

        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return reject(exchange, "Missing or malformed Authorization header (expected 'Bearer <token>')");
        }

        Claims claims;
        try {
            claims = jwtUtil.validate(header.substring(7).trim());
        } catch (ExpiredJwtException e) {
            return reject(exchange, "Token expired - please log in again");
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Rejected invalid JWT on {}: {}", path, e.getMessage());
            return reject(exchange, "Invalid token");
        }

        ServerHttpRequest authenticated = builder
                .header("X-User-Id", claims.getSubject())
                .header("X-User-Email", String.valueOf(claims.get("email")))
                .header("X-User-Role", String.valueOf(claims.get("role")))
                .build();
        return chain.filter(exchange.mutate().request(authenticated).build());
    }

    boolean isPublic(String path) {
        return PUBLIC_PATHS.stream().anyMatch(p -> matcher.match(p, path));
    }

    private Mono<Void> reject(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        String body = String.format(
                "{\"timestamp\":\"%s\",\"status\":401,\"error\":\"Unauthorized\",\"message\":\"%s\",\"path\":\"%s\",\"service\":\"api-gateway\"}",
                Instant.now(), message, exchange.getRequest().getURI().getPath());
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100; // run before routing / load-balancing
    }
}
