package com.fintrust.exception;

import org.springframework.http.HttpStatus;

public class InvalidOperationException extends FinTrustException {
    public InvalidOperationException(String message) {
        super(message, HttpStatus.BAD_REQUEST, "INVALID_OPERATION");
    }
}
