CREATE TABLE audit_log (
                           id         UUID          PRIMARY KEY,
                           event_type VARCHAR(64)   NOT NULL,
                           principal  VARCHAR(255),
                           ip_address VARCHAR(64),
                           details    VARCHAR(1000),
                           created_at TIMESTAMPTZ   NOT NULL
);
CREATE INDEX idx_audit_created   ON audit_log(created_at DESC);
CREATE INDEX idx_audit_principal ON audit_log(principal);