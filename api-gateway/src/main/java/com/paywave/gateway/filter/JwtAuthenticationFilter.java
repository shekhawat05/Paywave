package com.paywave.gateway.filter;

import com.paywave.common.security.JwtClaims;
import com.paywave.common.security.JwtUtils;
import com.paywave.common.web.GatewayHeaders;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Central authentication for the whole platform.
 *
 * 1. Public paths (register, login) pass straight through.
 * 2. Every other path needs "Authorization: Bearer <jwt>". Missing, expired or forged -> 401 here,
 *    and the request never reaches a business service.
 * 3. For a valid token, the caller's id, username and role are added as X-User-* headers.
 *    Any X-User-* header the client sent itself is removed first, so nobody can pretend to be another user.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/register",
            "/api/auth/login",
            "/actuator/health");

    private final JwtUtils jwtUtils;

    public JwtAuthenticationFilter(JwtUtils jwtUtils) {
        this.jwtUtils = jwtUtils;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (PUBLIC_PATHS.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange.mutate().request(stripIdentityHeaders(request)).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange, "Missing Bearer token");
        }

        JwtClaims claims;
        try {
            claims = jwtUtils.validate(authHeader.substring(7));
        } catch (JwtUtils.InvalidTokenException e) {
            log.warn("Rejected token on {}: {}", path, e.getMessage());
            return unauthorized(exchange, "Invalid or expired token");
        }

        ServerHttpRequest authenticated = stripIdentityHeaders(request).mutate()
                .header(GatewayHeaders.USER_ID, String.valueOf(claims.userId()))
                .header(GatewayHeaders.USERNAME, claims.username())
                .header(GatewayHeaders.USER_ROLE, claims.role())
                .build();
        return chain.filter(exchange.mutate().request(authenticated).build());
    }

    private ServerHttpRequest stripIdentityHeaders(ServerHttpRequest request) {
        return request.mutate().headers(h -> {
            h.remove(GatewayHeaders.USER_ID);
            h.remove(GatewayHeaders.USERNAME);
            h.remove(GatewayHeaders.USER_ROLE);
        }).build();
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = """
                {"timestamp":"%s","status":401,"error":"Unauthorized","message":"%s","path":"%s","fieldErrors":{}}"""
                .formatted(Instant.now(), message, exchange.getRequest().getURI().getPath());
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    /** Runs right after the correlation id filter. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
