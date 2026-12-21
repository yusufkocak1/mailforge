package com.mailforge.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
    BAD_REQUEST(HttpStatus.BAD_REQUEST),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    TOTP_REQUIRED(HttpStatus.UNAUTHORIZED),
    TOTP_INVALID(HttpStatus.UNAUTHORIZED),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    MODULE_NOT_INSTALLED(HttpStatus.FORBIDDEN),
    MODULE_NOT_ENABLED(HttpStatus.FORBIDDEN),
    TENANT_SUSPENDED(HttpStatus.FORBIDDEN),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    CONFLICT(HttpStatus.CONFLICT),
    DOMAIN_TAKEN(HttpStatus.CONFLICT),
    ADDRESS_TAKEN(HttpStatus.CONFLICT),
    DOMAIN_NOT_VERIFIED(HttpStatus.UNPROCESSABLE_ENTITY),
    PLAN_LIMIT(HttpStatus.PAYMENT_REQUIRED),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
