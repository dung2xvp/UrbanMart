CREATE TABLE order_return_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id        UUID NOT NULL REFERENCES orders(id) ON DELETE RESTRICT,
    customer_id     UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status          VARCHAR(30) NOT NULL DEFAULT 'REQUESTED',
    reason          VARCHAR(500) NOT NULL,
    admin_note      VARCHAR(500),
    reviewed_by     UUID REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at     TIMESTAMPTZ,
    received_at     TIMESTAMPTZ,
    refund_amount   NUMERIC(12, 2) NOT NULL DEFAULT 0,
    refund_reference VARCHAR(150),
    refunded_by     UUID REFERENCES users(id) ON DELETE SET NULL,
    refunded_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_order_return_status
        CHECK (status IN ('REQUESTED', 'APPROVED', 'REJECTED', 'REFUND_PENDING', 'REFUNDED')),
    CONSTRAINT chk_order_return_refund_amount CHECK (refund_amount >= 0)
);

CREATE INDEX idx_order_return_requests_status_created
    ON order_return_requests(status, created_at);
CREATE INDEX idx_order_return_requests_customer_order
    ON order_return_requests(customer_id, order_id, created_at DESC);

CREATE TABLE order_return_items (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_return_id     UUID NOT NULL REFERENCES order_return_requests(id) ON DELETE CASCADE,
    order_item_id       UUID NOT NULL REFERENCES order_items(id) ON DELETE RESTRICT,
    requested_quantity  INTEGER NOT NULL,
    approved_quantity   INTEGER NOT NULL DEFAULT 0,
    received_quantity   INTEGER NOT NULL DEFAULT 0,
    sellable_quantity   INTEGER NOT NULL DEFAULT 0,
    refund_amount       NUMERIC(12, 2) NOT NULL DEFAULT 0,
    CONSTRAINT uq_order_return_items_request_item UNIQUE (order_return_id, order_item_id),
    CONSTRAINT chk_order_return_item_quantities CHECK (
        requested_quantity > 0
        AND approved_quantity >= 0
        AND approved_quantity IN (0, requested_quantity)
        AND received_quantity >= 0
        AND received_quantity IN (0, approved_quantity)
        AND sellable_quantity >= 0
        AND sellable_quantity <= received_quantity
    ),
    CONSTRAINT chk_order_return_item_refund_amount CHECK (refund_amount >= 0)
);

CREATE INDEX idx_order_return_items_order_item ON order_return_items(order_item_id);
