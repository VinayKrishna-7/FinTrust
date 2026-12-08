package com.fintrust.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedAccessException extends FinTrustException {
    public UnauthorizedAccessException(String message) {
        super(message, HttpStatus.FORBIDDEN, "UNAUTHORIZED_ACCESS");
    }
}
