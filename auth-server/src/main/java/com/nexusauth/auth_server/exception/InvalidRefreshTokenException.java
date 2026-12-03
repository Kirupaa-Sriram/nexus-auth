package com.nexusauth.auth_server.exception;

public class InvalidRefreshTokenException extends RuntimeException {
    public InvalidRefreshTokenException(String internalReason) {
        super(internalReason);
    }
}
