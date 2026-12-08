package com.fintrust.exception;

import org.springframework.http.HttpStatus;

public class AccountInactiveException extends FinTrustException {
    public AccountInactiveException(String message) {
        super(message, HttpStatus.BAD_REQUEST, "ACCOUNT_INACTIVE");
    }
}
