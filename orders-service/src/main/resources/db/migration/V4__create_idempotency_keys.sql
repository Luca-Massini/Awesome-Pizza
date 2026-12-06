CREATE TABLE order_idempotency_keys (
    id UUID PRIMARY KEY,
    request_payload TEXT,
    order_id VARCHAR(36) REFERENCES active_orders(id),
    expires_at TIMESTAMP WITH TIME ZONE,
    CHECK ((request_payload IS NULL AND order_id IS NULL AND expires_at IS NULL)
        OR (request_payload IS NOT NULL AND order_id IS NOT NULL AND expires_at IS NOT NULL))
);
