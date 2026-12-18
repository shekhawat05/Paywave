package com.paywave.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Creates and verifies HMAC-signed JWTs (jjwt picks HS256/HS384/HS512 from the key length;
 * the demo secret is 58 bytes, so tokens are HS384).
 *
 * auth-service uses {@link #generateToken} at login; api-gateway uses {@link #validate} on every request.
 * Both are built with the same secret, which is what lets the gateway trust tokens it did not issue.
 */
public class JwtUtils {

    private static final String ISSUER = "paywave-auth";

    private final SecretKey key;
    private final Duration validity;

    public JwtUtils(String secret, Duration validity) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes (256 bits) for HMAC-SHA signing");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.validity = validity;
    }

    public String generateToken(Long userId, String username, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(username)
                .claim("uid", userId)
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(validity)))
                .signWith(key)
                .compact();
    }

    /**
     * Checks the signature, the expiry and the issuer.
     *
     * @throws InvalidTokenException when anything about the token is wrong
     */
    public JwtClaims validate(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(ISSUER)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Number uid = claims.get("uid", Number.class);
            return new JwtClaims(uid == null ? null : uid.longValue(),
                    claims.getSubject(),
                    claims.get("role", String.class));
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException(e.getMessage());
        }
    }

    public long validitySeconds() {
        return validity.toSeconds();
    }

    public static class InvalidTokenException extends RuntimeException {
        public InvalidTokenException(String message) {
            super(message);
        }
    }
}
