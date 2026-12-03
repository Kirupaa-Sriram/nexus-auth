CREATE TABLE roles (
                       id   BIGSERIAL   PRIMARY KEY,
                       name VARCHAR(32) NOT NULL UNIQUE
);

CREATE TABLE user_roles (
                            user_id UUID   NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                            role_id BIGINT NOT NULL REFERENCES roles(id),
                            PRIMARY KEY (user_id, role_id)
);
CREATE INDEX idx_user_roles_role ON user_roles(role_id);

INSERT INTO roles(name) VALUES ('ROLE_USER'), ('ROLE_ADMIN');

-- every pre-existing user becomes ROLE_USER
INSERT INTO user_roles(user_id, role_id)
SELECT u.id, r.id FROM users u CROSS JOIN roles r WHERE r.name = 'ROLE_USER';

ALTER TABLE users
    ALTER COLUMN password DROP NOT NULL,                 -- Google-only users have no password
    ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN google_sub     VARCHAR(64) UNIQUE,
    ADD COLUMN display_name   VARCHAR(255),
    ADD COLUMN picture_url    VARCHAR(512);