package com.nexusauth.notes.dto;

import com.nexusauth.notes.entity.Attachment;

import java.time.Instant;
import java.util.UUID;

public record AttachmentResponse(UUID id, UUID noteId, String fileName, String contentType,
                                 long sizeBytes, String sha256, Instant createdAt) {
    public static AttachmentResponse from(Attachment a) {
        return new AttachmentResponse(a.getId(), a.getNoteId(), a.getFileName(), a.getContentType(),
                a.getSizeBytes(), a.getSha256(), a.getCreatedAt());
    }
}
