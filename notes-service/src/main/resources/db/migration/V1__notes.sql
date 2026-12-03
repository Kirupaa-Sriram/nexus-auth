CREATE TABLE notes (
                       id         UUID         PRIMARY KEY,
                       owner_id   VARCHAR(64)  NOT NULL,
                       title      VARCHAR(200) NOT NULL,
                       content    TEXT         NOT NULL DEFAULT '',
                       created_at TIMESTAMPTZ  NOT NULL,
                       updated_at TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_notes_owner ON notes(owner_id, updated_at DESC);