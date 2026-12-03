package com.nexusauth.notes.dto;

import com.nexusauth.notes.entity.Note;

import java.time.Instant;
import java.util.UUID;

public record NoteResponse(UUID id, String ownerId, String title, String content, Instant createdAt, Instant updatedAt) {
    public static NoteResponse from(Note n) { return new NoteResponse(n.getId(), n.getOwnerId(), n.getTitle(), n.getContent(), n.getCreatedAt(), n.getUpdatedAt()); }
}
