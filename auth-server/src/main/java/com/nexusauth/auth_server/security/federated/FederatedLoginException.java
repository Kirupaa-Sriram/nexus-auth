package com.nexusauth.auth_server.security.federated;

public class FederatedLoginException extends RuntimeException {
    public FederatedLoginException(String message) {
        super(message);
    }
}
