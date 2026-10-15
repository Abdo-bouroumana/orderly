-- Employees and admins (docs/database-design.md, section 3.1).
-- Deleting a user is a soft delete: deleted_at is set, the row stays.

CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100),
    role          VARCHAR(10)  NOT NULL,
    status        VARCHAR(10)  NOT NULL DEFAULT 'INVITED',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_login_at TIMESTAMPTZ,
    deleted_at    TIMESTAMPTZ,

    CONSTRAINT ck_users_role   CHECK (role IN ('ADMIN', 'USER')),
    CONSTRAINT ck_users_status CHECK (status IN ('INVITED', 'ACTIVE', 'INACTIVE')),

    -- Emails are always stored in lowercase (decision D3)
    CONSTRAINT ck_users_email_lowercase CHECK (email = lower(email)),

    -- A password is required once the invitation has been accepted
    CONSTRAINT ck_users_password_unless_invited
        CHECK (status = 'INVITED' OR password_hash IS NOT NULL),

    -- The founder account (id = 1) is always an active, non-deleted admin
    CONSTRAINT ck_users_founder_protected
        CHECK (id <> 1 OR (role = 'ADMIN' AND status = 'ACTIVE' AND deleted_at IS NULL))
);

-- Email is unique among accounts that are not deleted (USR-06)
CREATE UNIQUE INDEX ux_users_email_not_deleted ON users (email) WHERE deleted_at IS NULL;
