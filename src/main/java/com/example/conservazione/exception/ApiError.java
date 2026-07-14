package com.example.conservazione.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * Consistent error envelope returned by every failing endpoint.
 *
 * @param timestamp when the error occurred
 * @param status    HTTP status code
 * @param error     HTTP reason phrase
 * @param message   human-readable, safe-to-expose summary
 * @param path      request URI that produced the error
 * @param details   optional per-field validation messages
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldViolation> details
) {

    public record FieldViolation(String field, String message) {
    }

    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(Instant.now(), status, error, message, path, List.of());
    }

    public static ApiError of(int status, String error, String message, String path,
                              List<FieldViolation> details) {
        return new ApiError(Instant.now(), status, error, message, path, details);
    }
}
