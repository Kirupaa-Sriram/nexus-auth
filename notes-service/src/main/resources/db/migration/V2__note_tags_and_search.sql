-- Tags: one row per (note, tag). Tags are stored lower-case (normalised in the entity).
CREATE TABLE note_tags (
    note_id UUID        NOT NULL REFERENCES notes(id) ON DELETE CASCADE,
    tag     VARCHAR(30) NOT NULL,
    PRIMARY KEY (note_id, tag)
);
CREATE INDEX idx_note_tags_tag ON note_tags (tag, note_id);

-- Substring search (LIKE '%x%') cannot use a b-tree index. Trigram GIN indexes can.
-- pg_trgm is a "trusted" extension on PostgreSQL 13+, so the database owner may create it.
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE INDEX idx_notes_title_trgm   ON notes USING gin (lower(title)   gin_trgm_ops);
CREATE INDEX idx_notes_content_trgm ON notes USING gin (lower(content) gin_trgm_ops);
