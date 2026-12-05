package com.bridgelabz.labone.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.Map;

/**
 * Standard wrapper for all error responses,
 * produced by the global exception handler.
 */
@Getter
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    private final int statusCode;

    // HTTP reason, e.g. "Not Found"
    private final String error;

    // human-readable detail
    private final String message;

    // request URI
    private final String path;

    // validation errors, null if none
    private final Map<String, String> fieldErrors;

    @Builder.Default
    private final Instant timestamp = Instant.now();

    public static ErrorResponse of(int statusCode,
                                   String error,
                                   String message,
                                   String path) {
        return ErrorResponse.builder()
                .statusCode(statusCode)
                .error(error)
                .message(message)
                .path(path)
                .build();
    }

    /** Overload for validation failures. */
    public static ErrorResponse of(int statusCode,
                                   String error,
                                   String message,
                                   String path,
                                   Map<String, String> fieldErrors) {
        return ErrorResponse.builder()
                .statusCode(statusCode)
                .error(error)
                .message(message)
                .path(path)
                .fieldErrors(fieldErrors)
                .build();
    }
}
