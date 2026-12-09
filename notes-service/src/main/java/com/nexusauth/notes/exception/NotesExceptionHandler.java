package com.nexusauth.notes.exception;

import com.nexusauth.common.web.Problems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** Highest precedence so these win over nexus-common's catch-all. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class NotesExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(NotesExceptionHandler.class);

    @ExceptionHandler(AttachmentRejectedException.class)
    ProblemDetail rejected(AttachmentRejectedException ex) { return Problems.of(ex.status(), ex.getMessage()); }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail tooLarge(MaxUploadSizeExceededException ex) {
        return Problems.of(HttpStatus.PAYLOAD_TOO_LARGE, "File exceeds the maximum upload size");
    }

    @ExceptionHandler(StorageException.class)
    ProblemDetail storage(StorageException ex) {
        log.error("Object storage failure", ex);
        return Problems.of(HttpStatus.BAD_GATEWAY, "Attachment storage is temporarily unavailable");
    }
}
