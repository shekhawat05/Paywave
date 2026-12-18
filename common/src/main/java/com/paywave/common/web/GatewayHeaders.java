package com.paywave.common.web;

/**
 * Headers the API gateway adds after it has verified the JWT.
 * Downstream services read the caller's identity from these instead of parsing the token again.
 */
public final class GatewayHeaders {

    public static final String USER_ID = "X-User-Id";
    public static final String USERNAME = "X-Username";
    public static final String USER_ROLE = "X-User-Role";
    public static final String CORRELATION_ID = "X-Correlation-Id";

    private GatewayHeaders() {
    }
}
