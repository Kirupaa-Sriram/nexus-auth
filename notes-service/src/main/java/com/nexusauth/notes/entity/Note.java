package com.nexusauth.notes.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notes")
public class Note {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "owner_id", nullable = false, updatable = false, length = 64)
    private String ownerId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 10000)
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Note() {}
    public Note(String ownerId, String title, String content) { this.ownerId = ownerId; this.title = title; this.content = content == null ? "" : content; }

    public void update(String title, String content) { this.title = title; this.content = content == null ? "" : content; this.updatedAt = Instant.now(); }
    public UUID getId() { return id; } public String getOwnerId() { return ownerId; }
    public String getTitle() { return title; } public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; } public Instant getUpdatedAt() { return updatedAt; }
}
