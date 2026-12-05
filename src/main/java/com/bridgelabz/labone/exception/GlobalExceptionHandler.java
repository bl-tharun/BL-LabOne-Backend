
package com.bridgelabz.labone.exception;

import com.bridgelabz.labone.response.ErrorResponse;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // Handle request body validation errors
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        Map<String, String> fieldErrors = new LinkedHashMap<>();

        ex.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.put(
                        error.getField(),
                        String.valueOf(error.getDefaultMessage())
                )
        );

        ErrorResponse errorResponse = ErrorResponse.of(
                status.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Validation failed",
                getRequestPath(request),
                fieldErrors
        );

        return handleExceptionInternal(
                ex,
                errorResponse,
                headers,
                status,
                request
        );
    }

    // Handle optimistic locking errors
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> staleVersion(
            ObjectOptimisticLockingFailureException ex,
            HttpServletRequest request) {

        log.warn("Optimistic locking failure", ex);

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                "The record was changed by someone else; reload and try again",
                request.getRequestURI()
        );

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(errorResponse);
    }

    // Handle database integrity violations
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> dataIntegrity(
            DataIntegrityViolationException ex,
            HttpServletRequest request) {

        log.warn("Data integrity violation", ex);

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                "The change conflicts with existing data",
                request.getRequestURI()
        );

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(errorResponse);
    }

    // Handle all unexpected exceptions
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> unexpected(
            Exception ex,
            HttpServletRequest request) {

        log.error("Unhandled error", ex);

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                "Something went wrong",
                request.getRequestURI()
        );

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorResponse);
    }

    /*
     * Convert Spring ProblemDetail responses into our standard ErrorResponse.
     *
     * This also handles inherited Spring MVC exceptions and Spring
     * ErrorResponseException responses, including custom 404, 409 and 422
     * exceptions handled by ResponseEntityExceptionHandler.
     */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        if (body instanceof ProblemDetail problemDetail) {

            HttpStatus httpStatus = HttpStatus.resolve(status.value());

            String error = problemDetail.getTitle();

            if (error == null && httpStatus != null) {
                error = httpStatus.getReasonPhrase();
            }

            if (error == null) {
                error = "Request Error";
            }

            String message = problemDetail.getDetail();

            if (message == null || message.isBlank()) {
                message = "The request could not be completed";
            }

            ErrorResponse errorResponse = ErrorResponse.of(
                    status.value(),
                    error,
                    message,
                    getRequestPath(request)
            );

            body = errorResponse;
        }

        return super.createResponseEntity(
                body,
                headers,
                status,
                request
        );
    }

    // Get the request URI
    private String getRequestPath(WebRequest request) {

        if (request instanceof ServletWebRequest servletWebRequest) {
            return servletWebRequest.getRequest().getRequestURI();
        }

        return request.getDescription(false);
    }
}
