-- Attachment METADATA lives here; the bytes live in S3 (LocalStack in dev) under storage_key.
CREATE TABLE attachments (
    id           UUID          PRIMARY KEY,
    note_id      UUID          NOT NULL REFERENCES notes(id) ON DELETE CASCADE,
    owner_id     VARCHAR(64)   NOT NULL,
    file_name    VARCHAR(255)  NOT NULL,
    content_type VARCHAR(100)  NOT NULL,
    size_bytes   BIGINT        NOT NULL,
    sha256       VARCHAR(64)   NOT NULL,
    storage_key  VARCHAR(512)  NOT NULL UNIQUE,
    created_at   TIMESTAMPTZ   NOT NULL
);
CREATE INDEX idx_attachments_note ON attachments (note_id);
