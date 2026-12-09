package com.nexusauth.notes.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Metadata about a file stored in object storage. The bytes are never in PostgreSQL. */
@Entity
@Table(name = "attachments")
public class Attachment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "note_id", nullable = false, updatable = false)
    private UUID noteId;

    @Column(name = "owner_id", nullable = false, updatable = false, length = 64)
    private String ownerId;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "sha256", nullable = false, length = 64)
    private String sha256;

    @Column(name = "storage_key", nullable = false, unique = true, length = 512)
    private String storageKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Attachment() {}

    public Attachment(UUID noteId, String ownerId, String fileName, String contentType,
                      long sizeBytes, String sha256, String storageKey) {
        this.noteId = noteId; this.ownerId = ownerId; this.fileName = fileName; this.contentType = contentType;
        this.sizeBytes = sizeBytes; this.sha256 = sha256; this.storageKey = storageKey;
    }

    public UUID getId() { return id; }
    public UUID getNoteId() { return noteId; }
    public String getOwnerId() { return ownerId; }
    public String getFileName() { return fileName; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public String getSha256() { return sha256; }
    public String getStorageKey() { return storageKey; }
    public Instant getCreatedAt() { return createdAt; }
}
