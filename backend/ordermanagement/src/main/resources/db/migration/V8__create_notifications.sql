-- The bell: one row per recipient (docs/database-design.md, section 3.7).
-- Emails are not stored.

CREATE TABLE notifications (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT      NOT NULL,   -- the recipient
    type        VARCHAR(40) NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id   BIGINT      NOT NULL,   -- no foreign key: it can point to different tables
    data        JSONB,                  -- values shown in the message: title, status, reason...
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at     TIMESTAMPTZ,            -- empty = unread

    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_notifications_type CHECK (type IN (
        'ORDER_CREATED_FOR_YOU', 'ORDER_STATUS_CHANGED', 'ORDER_EDITED', 'RETURN_DECIDED',
        'ORDER_TO_REVIEW', 'RETURN_TO_REVIEW', 'ACCOUNT_CHANGED')),
    CONSTRAINT ck_notifications_target_type CHECK (target_type IN ('USER', 'ORDER', 'RETURN_REQUEST'))
);

-- The list: one user's notifications, newest first
CREATE INDEX ix_notifications_user_created ON notifications (user_id, created_at DESC);

-- The unread count, asked for once a minute by every open page: only unread rows are indexed
CREATE INDEX ix_notifications_unread ON notifications (user_id) WHERE read_at IS NULL;

-- The application can add and read notifications, and mark them as read. It can't change what
-- a notification says: UPDATE is granted on the read_at column only.
GRANT SELECT, INSERT ON notifications TO "${app_user}";
GRANT UPDATE (read_at) ON notifications TO "${app_user}";
