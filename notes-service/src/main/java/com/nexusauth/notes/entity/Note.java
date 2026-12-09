package com.nexusauth.notes.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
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

    // @BatchSize turns "one SELECT per note" into "one SELECT per 50 notes" when a page of notes is mapped to DTOs.
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "note_tags", joinColumns = @JoinColumn(name = "note_id"))
    @Column(name = "tag", nullable = false, length = 30)
    @BatchSize(size = 50)
    private Set<String> tags = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Note() {}

    public Note(String ownerId, String title, String content, Collection<String> tags) {
        this.ownerId = ownerId;
        this.title = title;
        this.content = content == null ? "" : content;
        replaceTags(tags);
    }

    /** @param tags null means "leave tags unchanged" (PUT without a tags field must not wipe them) */
    public void update(String title, String content, Collection<String> tags) {
        this.title = title;
        this.content = content == null ? "" : content;
        if (tags != null) replaceTags(tags);
        this.updatedAt = Instant.now();
    }

    private void replaceTags(Collection<String> newTags) {
        this.tags.clear();
        if (newTags != null) newTags.forEach(t -> this.tags.add(normalizeTag(t)));
    }

    public static String normalizeTag(String tag) { return tag.trim().toLowerCase(Locale.ROOT); }

    public UUID getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public Set<String> getTags() { return Collections.unmodifiableSet(tags); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
