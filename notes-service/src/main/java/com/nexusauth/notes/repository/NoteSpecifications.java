package com.nexusauth.notes.repository;

import com.nexusauth.notes.entity.Note;
import jakarta.persistence.criteria.Join;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

/**
 * Composable, null-safe query fragments. A blank filter returns null, which Specification.and(...) ignores,
 * so "no q and no tag" is simply "all my notes". Every search is ALWAYS scoped by owner first.
 */
public final class NoteSpecifications {
    private NoteSpecifications() {}

    public static Specification<Note> ownedBy(String ownerId) {
        return (root, query, cb) -> cb.equal(root.get("ownerId"), ownerId);
    }

    public static Specification<Note> textContains(String text) {
        if (text == null || text.isBlank()) return null;
        String pattern = "%" + escapeLike(text.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.like(cb.lower(root.get("content")), pattern, '\\'));
    }

    public static Specification<Note> hasTag(String tag) {
        if (tag == null || tag.isBlank()) return null;
        String normalized = Note.normalizeTag(tag);
        return (root, query, cb) -> {
            Join<Note, String> tags = root.join("tags");
            return cb.equal(tags, normalized);
        };
    }

    /** User input must not be able to inject LIKE wildcards. */
    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
