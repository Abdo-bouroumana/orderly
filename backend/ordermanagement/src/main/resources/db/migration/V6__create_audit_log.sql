-- Permanent record of important actions (docs/database-design.md, section 3.6).
-- The application account can only insert and read rows (see V7).

CREATE TABLE audit_log (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id    BIGINT,                 -- empty for system actions and unknown-email logins
    action      VARCHAR(50) NOT NULL,   -- e.g. ORDER_CREATED, USER_DEACTIVATED, LOGIN_FAILED
    target_type VARCHAR(30),
    target_id   BIGINT,                 -- no foreign key: it can point to different tables
    details     JSONB,                  -- old/new values, reason... never passwords or tokens
    ip_address  VARCHAR(45),            -- long enough for IPv6
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT fk_audit_log_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_audit_log_target_type CHECK (target_type IN ('USER', 'ORDER', 'RETURN_REQUEST'))
);

CREATE INDEX ix_audit_log_created ON audit_log (created_at DESC);
CREATE INDEX ix_audit_log_actor   ON audit_log (actor_id);
CREATE INDEX ix_audit_log_target  ON audit_log (target_type, target_id);
