package com.nexusauth.notes.exception;

import org.springframework.http.HttpStatus;

public class AttachmentRejectedException extends RuntimeException {
    private final HttpStatus status;
    public AttachmentRejectedException(HttpStatus status, String message) { super(message); this.status = status; }
    public HttpStatus status() { return status; }
}
