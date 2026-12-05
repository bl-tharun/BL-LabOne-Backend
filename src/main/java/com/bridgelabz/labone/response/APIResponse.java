package com.bridgelabz.labone.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.Instant;

/**
 * Standard wrapper for all successful API responses.
 *
 * @param <T> type of the response payload
 */
@Getter
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)

// omit null fields (e.g. data) from JSON
@JsonInclude(JsonInclude.Include.NON_NULL)
public class APIResponse<T> {

    private final int statusCode;
    private final String message;
    private final T data;


    // UTC, timezone-safe
    @Builder.Default
    private final Instant timestamp = Instant.now();

    /**
     * Success with a payload and custom status.
     */
    public static <T> APIResponse<T> success(int statusCode,
                                             String message,
                                             T data) {
        return APIResponse.<T>builder()
                .statusCode(statusCode)
                .message(message)
                .data(data)
                .build();
    }

    /**
     * Success without a payload (e.g. delete operations).
     */
    public static <T> APIResponse<T> success(int statusCode,
                                             String message) {
        return success(statusCode, message, null);
    }

    /**
     * 200 OK shortcut.
     */
    public static <T> APIResponse<T> ok(String message, T data) {
        return success(HttpStatus.OK.value(), message, data);
    }

    /**
     * 201 Created shortcut.
     */
    public static <T> APIResponse<T> created(String message, T data) {
        return success(HttpStatus.CREATED.value(), message, data);
    }
}