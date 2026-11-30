ALTER TABLE orders
    ADD COLUMN refund_reference VARCHAR(150),
    ADD COLUMN refunded_at TIMESTAMPTZ,
    ADD COLUMN refunded_by UUID,
    ADD CONSTRAINT fk_orders_refunded_by
        FOREIGN KEY (refunded_by) REFERENCES users(id);
