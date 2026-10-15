-- Return requests for delivered products (docs/database-design.md, section 3.3).
-- Rules that depend on the order (DELIVERED PRODUCT, 7-day window, owner,
-- four-eyes) are checked in the backend.

CREATE TABLE return_requests (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id      BIGINT      NOT NULL,
    reason        TEXT        NOT NULL,
    status        VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    admin_comment TEXT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    decided_at    TIMESTAMPTZ,
    decided_by    BIGINT,

    CONSTRAINT fk_return_requests_order      FOREIGN KEY (order_id)   REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_return_requests_decided_by FOREIGN KEY (decided_by) REFERENCES users (id)  ON DELETE RESTRICT,

    CONSTRAINT ck_return_requests_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT ck_return_requests_reason_not_blank CHECK (length(trim(reason)) > 0),

    -- A rejection always has a reason ("IS NOT NULL" needed: see ck_orders_quantity_matches_type)
    CONSTRAINT ck_return_requests_rejected_has_comment
        CHECK (status <> 'REJECTED' OR (admin_comment IS NOT NULL AND length(trim(admin_comment)) > 0)),

    -- An accepted or rejected request records which admin decided
    CONSTRAINT ck_return_requests_decision_has_admin
        CHECK (status NOT IN ('ACCEPTED', 'REJECTED') OR decided_by IS NOT NULL),

    -- A pending request has no decision yet; a closed one has a date
    CONSTRAINT ck_return_requests_pending_undecided
        CHECK (status <> 'PENDING' OR (decided_at IS NULL AND decided_by IS NULL)),
    CONSTRAINT ck_return_requests_closed_has_date
        CHECK (status = 'PENDING' OR decided_at IS NOT NULL),

    -- A withdrawal is not an admin decision
    CONSTRAINT ck_return_requests_withdrawn_no_admin
        CHECK (status <> 'WITHDRAWN' OR decided_by IS NULL)
);

-- Only one PENDING request per order (RET-05)
CREATE UNIQUE INDEX ux_return_requests_one_pending ON return_requests (order_id) WHERE status = 'PENDING';
-- Admin list, filtered by status, newest first
CREATE INDEX ix_return_requests_status_created ON return_requests (status, created_at DESC);
