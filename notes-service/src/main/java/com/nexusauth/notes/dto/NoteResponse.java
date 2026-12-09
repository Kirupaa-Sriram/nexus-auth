package com.nexusauth.notes.dto;

import com.nexusauth.notes.entity.Note;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NoteResponse(UUID id, String ownerId, String title, String content, List<String> tags,
                           Instant createdAt, Instant updatedAt) {
    /** Call inside a transaction: tags are lazily loaded. */
    public static NoteResponse from(Note n) {
        return new NoteResponse(n.getId(), n.getOwnerId(), n.getTitle(), n.getContent(),
                n.getTags().stream().sorted().toList(), n.getCreatedAt(), n.getUpdatedAt());
    }
}