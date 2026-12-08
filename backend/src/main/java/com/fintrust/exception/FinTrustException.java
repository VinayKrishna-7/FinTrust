package com.fintrust.exception;

import org.springframework.http.HttpStatus;

public class FinTrustException extends RuntimeException {
    private final HttpStatus status;
    private final String errorCode;

    public FinTrustException(String message, HttpStatus status, String errorCode) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() { return status; }
    public String getErrorCode() { return errorCode; }
}
