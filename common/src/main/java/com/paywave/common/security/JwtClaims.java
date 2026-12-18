package com.paywave.common.security;

/** What we trust about a caller once their token has been verified. */
public record JwtClaims(Long userId, String username, String role) {
}
