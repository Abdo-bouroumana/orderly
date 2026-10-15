-- Orders placed by employees (docs/database-design.md, section 3.2).
-- Orders are never deleted: they are cancelled.

CREATE TABLE orders (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id       BIGINT       NOT NULL,
    created_by    BIGINT       NOT NULL,
    title         VARCHAR(150) NOT NULL,
    type          VARCHAR(10)  NOT NULL,
    quantity      INT,
    comment       TEXT         NOT NULL,
    status        VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    delivered_at  TIMESTAMPTZ,
    cancelled_at  TIMESTAMPTZ,
    cancelled_by  BIGINT,
    cancel_reason TEXT,

    CONSTRAINT fk_orders_user         FOREIGN KEY (user_id)      REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_orders_created_by   FOREIGN KEY (created_by)   REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_orders_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users (id) ON DELETE RESTRICT,

    CONSTRAINT ck_orders_type   CHECK (type IN ('PRODUCT', 'SERVICE')),
    CONSTRAINT ck_orders_status CHECK (status IN ('PENDING', 'CONFIRMED', 'DELIVERED', 'CANCELLED')),

    -- The founder account never has orders (BR-10)
    CONSTRAINT ck_orders_not_founder CHECK (user_id <> 1),

    -- PRODUCT: quantity >= 1. SERVICE: no quantity (BR-04).
    -- "IS NOT NULL" is required: a CHECK only refuses a row when its condition is
    -- false, and "NULL >= 1" is unknown (not false), so it would be accepted.
    CONSTRAINT ck_orders_quantity_matches_type CHECK (
        (type = 'PRODUCT' AND quantity IS NOT NULL AND quantity >= 1)
        OR (type = 'SERVICE' AND quantity IS NULL)
    ),

    -- Title and comment can't be empty or only spaces (BR-04)
    CONSTRAINT ck_orders_title_not_blank   CHECK (length(trim(title)) > 0),
    CONSTRAINT ck_orders_comment_not_blank CHECK (length(trim(comment)) > 0),

    -- Each final status has its date
    CONSTRAINT ck_orders_delivered_has_date CHECK (status <> 'DELIVERED' OR delivered_at IS NOT NULL),
    CONSTRAINT ck_orders_cancelled_has_date CHECK (status <> 'CANCELLED' OR cancelled_at IS NOT NULL)
);

-- "My orders": one user's orders, newest first
CREATE INDEX ix_orders_user_created ON orders (user_id, created_at DESC);
-- Admin list and dashboard counters
CREATE INDEX ix_orders_status ON orders (status);
