CREATE TABLE IF NOT EXISTS kitchen_queue_lock (id INTEGER PRIMARY KEY CHECK (id = 1));
MERGE INTO kitchen_queue_lock KEY(id) VALUES (1);
CREATE TABLE IF NOT EXISTS kitchen_orders (
    id VARCHAR(36) PRIMARY KEY,
    status VARCHAR(32) NOT NULL CHECK (status IN ('CONFIRMED', 'IN_PREPARATION', 'COMPLETED')),
    pizzas JSONB NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    confirmed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    claimed_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    sequence INTEGER NOT NULL CHECK (
        (status = 'CONFIRMED' AND sequence = 1)
        OR (status = 'IN_PREPARATION' AND sequence = 2)
        OR (status = 'COMPLETED' AND sequence = 3)),
    version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS kitchen_processed_events (
    id UUID PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL REFERENCES kitchen_orders(id),
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE IF NOT EXISTS outbox (
    id UUID PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL REFERENCES kitchen_orders(id),
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE
);
