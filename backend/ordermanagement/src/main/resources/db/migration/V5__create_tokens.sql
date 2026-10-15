-- Invitation/reset links and login sessions (docs/database-design.md, sections 3.4 and 3.5).
-- Only SHA-256 hashes of the tokens are stored, never the tokens themselves.

CREATE TABLE password_tokens (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    type       VARCHAR(10) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,

    CONSTRAINT fk_password_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_password_tokens_hash UNIQUE (token_hash),
    CONSTRAINT ck_password_tokens_type CHECK (type IN ('INVITE', 'RESET')),
    CONSTRAINT ck_password_tokens_expiry_after_creation CHECK (expires_at > created_at)
);

CREATE INDEX ix_password_tokens_user ON password_tokens (user_id);


CREATE TABLE refresh_tokens (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    family_id  UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,

    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT ck_refresh_tokens_expiry_after_creation CHECK (expires_at > created_at)
);

CREATE INDEX ix_refresh_tokens_user   ON refresh_tokens (user_id);
-- Revoking a whole session (all tokens of one login) at once
CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);
