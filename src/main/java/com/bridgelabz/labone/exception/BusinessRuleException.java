package com.bridgelabz.labone.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** 422: a business rule refused the request, e.g. an assignee ranked at or above the assigner. */
public class BusinessRuleException extends ErrorResponseException {

    public BusinessRuleException(String detail) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, detail), null);
    }
}
