package com.paywave.common.web;

import java.time.Instant;
import java.util.Map;

/** The same error JSON shape from every service, so clients handle errors one way. */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors) {

    public static ErrorResponse of(int status, String error, String message, String path) {
        return new ErrorResponse(Instant.now(), status, error, message, path, Map.of());
    }
}
