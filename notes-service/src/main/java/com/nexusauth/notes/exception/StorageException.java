package com.nexusauth.notes.exception;

/** Object storage (S3) failed. Mapped to 502 so clients can tell "our dependency is down" from "your request is bad". */
public class StorageException extends RuntimeException {
    public StorageException(String message, Throwable cause) { super(message, cause); }
}
