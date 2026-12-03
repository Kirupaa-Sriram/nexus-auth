CREATE TABLE refresh_tokens (
                                id          UUID         PRIMARY KEY,
                                token_hash  VARCHAR(64)  NOT NULL UNIQUE,            -- SHA-256 hex; raw token is never stored
                                user_id     UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                family_id   UUID         NOT NULL,
                                expires_at  TIMESTAMPTZ  NOT NULL,
                                revoked_at  TIMESTAMPTZ,
                                replaced_by UUID,
                                created_at  TIMESTAMPTZ  NOT NULL,
                                user_agent  VARCHAR(255),
                                ip_address  VARCHAR(45)
);
CREATE INDEX idx_rt_family ON refresh_tokens(family_id);
CREATE INDEX idx_rt_user   ON refresh_tokens(user_id);
CREATE INDEX idx_rt_expiry ON refresh_tokens(expires_at);