CREATE TABLE stock_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id       UUID NOT NULL REFERENCES branches(id),
    requested_by    UUID NOT NULL REFERENCES users(id),
    status          VARCHAR(30) NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN (
                        'PENDING',
                        'APPROVED',
                        'PARTIALLY_RECEIVED',
                        'COMPLETED',
                        'CLOSED',
                        'REJECTED',
                        'CANCELLED'
                    )),
    reason          VARCHAR(500) NOT NULL,
    admin_note      VARCHAR(500),
    reviewed_by     UUID REFERENCES users(id),
    reviewed_at     TIMESTAMPTZ,
    close_note      VARCHAR(500),
    closed_by       UUID REFERENCES users(id),
    closed_at       TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_stock_requests_branch_created
    ON stock_requests (branch_id, created_at DESC);
CREATE INDEX idx_stock_requests_status_created
    ON stock_requests (status, created_at DESC);

CREATE TABLE stock_request_items (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    stock_request_id    UUID NOT NULL REFERENCES stock_requests(id) ON DELETE CASCADE,
    product_id          UUID NOT NULL REFERENCES products(id),
    requested_quantity  INTEGER NOT NULL CHECK (requested_quantity > 0),
    approved_quantity   INTEGER NOT NULL DEFAULT 0 CHECK (approved_quantity >= 0),
    received_quantity   INTEGER NOT NULL DEFAULT 0 CHECK (received_quantity >= 0),
    CONSTRAINT uq_stock_request_items_request_product
        UNIQUE (stock_request_id, product_id),
    CONSTRAINT chk_stock_request_item_approved_quantity
        CHECK (approved_quantity <= requested_quantity),
    CONSTRAINT chk_stock_request_item_received_quantity
        CHECK (received_quantity <= approved_quantity)
);

CREATE INDEX idx_stock_request_items_request
    ON stock_request_items (stock_request_id);

ALTER TABLE branch_inventory_lots
    ADD COLUMN stock_request_item_id UUID
        REFERENCES stock_request_items(id);

ALTER TABLE inventory_movements
    ADD COLUMN stock_request_item_id UUID
        REFERENCES stock_request_items(id);

CREATE INDEX idx_branch_inventory_lots_stock_request_item
    ON branch_inventory_lots (stock_request_item_id);
CREATE INDEX idx_inventory_movements_stock_request_item
    ON inventory_movements (stock_request_item_id);
