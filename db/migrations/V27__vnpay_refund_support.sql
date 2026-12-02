ALTER TABLE payments
    ADD COLUMN transaction_date VARCHAR(14);

UPDATE payments
SET transaction_date = to_char(
    created_at AT TIME ZONE 'Asia/Ho_Chi_Minh',
    'YYYYMMDDHH24MISS'
)
WHERE provider = 'VNPAY'
  AND transaction_date IS NULL;

ALTER TABLE order_return_requests
    ADD COLUMN refund_request_id VARCHAR(32);

CREATE UNIQUE INDEX uq_order_return_requests_refund_request_id
    ON order_return_requests(refund_request_id)
    WHERE refund_request_id IS NOT NULL;
