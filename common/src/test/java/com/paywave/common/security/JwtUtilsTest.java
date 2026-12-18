package com.paywave.common.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilsTest {

    private static final String SECRET = "this-is-a-test-secret-with-at-least-32-bytes!";

    @Test
    void tokenRoundTripKeepsClaims() {
        JwtUtils jwt = new JwtUtils(SECRET, Duration.ofMinutes(5));

        String token = jwt.generateToken(42L, "karan", "USER");
        JwtClaims claims = jwt.validate(token);

        assertThat(claims.userId()).isEqualTo(42L);
        assertThat(claims.username()).isEqualTo("karan");
        assertThat(claims.role()).isEqualTo("USER");
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = new JwtUtils("another-secret-that-is-also-long-enough-123", Duration.ofMinutes(5))
                .generateToken(1L, "mallory", "ADMIN");

        assertThatThrownBy(() -> new JwtUtils(SECRET, Duration.ofMinutes(5)).validate(token))
                .isInstanceOf(JwtUtils.InvalidTokenException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtUtils jwt = new JwtUtils(SECRET, Duration.ofSeconds(-1));
        String token = jwt.generateToken(1L, "karan", "USER");

        assertThatThrownBy(() -> jwt.validate(token))
                .isInstanceOf(JwtUtils.InvalidTokenException.class);
    }

    @Test
    void shortSecretIsRefused() {
        assertThatThrownBy(() -> new JwtUtils("too-short", Duration.ofMinutes(5)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
