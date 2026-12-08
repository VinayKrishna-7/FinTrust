package com.fintrust.exception;

import org.springframework.http.HttpStatus;

public class DuplicateRequestException extends FinTrustException {
    public DuplicateRequestException(String message) {
        super(message, HttpStatus.CONFLICT, "DUPLICATE_REQUEST");
    }
}
