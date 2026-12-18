package com.paywave.gateway.config;

import com.paywave.common.security.JwtUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class JwtConfig {

    /** Same secret as auth-service, so the gateway can verify the signature of tokens auth-service issued. */
    @Bean
    public JwtUtils jwtUtils(@Value("${jwt.secret}") String secret,
                             @Value("${jwt.expiration-minutes}") long expirationMinutes) {
        return new JwtUtils(secret, Duration.ofMinutes(expirationMinutes));
    }
}
