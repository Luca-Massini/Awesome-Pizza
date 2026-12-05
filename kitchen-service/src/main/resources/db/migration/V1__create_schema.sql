CREATE TABLE kitchen_queue_lock (
    id INTEGER PRIMARY KEY CHECK (id = 1)
);

CREATE TABLE kitchen_orders (
    id VARCHAR(36) PRIMARY KEY,
    status VARCHAR(32) NOT NULL
        CHECK (status IN ('CONFIRMED', 'IN_PREPARATION', 'COMPLETED')),
    pizzas JSONB NOT NULL CHECK (jsonb_typeof(pizzas) = 'array'),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    confirmed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    claimed_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    sequence INTEGER NOT NULL CHECK (
        (status = 'CONFIRMED' AND sequence = 1)
        OR (status = 'IN_PREPARATION' AND sequence = 2)
        OR (status = 'COMPLETED' AND sequence = 3)
    ),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_kitchen_queue ON kitchen_orders(status, confirmed_at, id);
CREATE UNIQUE INDEX uq_kitchen_single_in_preparation
    ON kitchen_orders(status) WHERE status = 'IN_PREPARATION';

CREATE TABLE kitchen_processed_events (
    id UUID PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL REFERENCES kitchen_orders(id),
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kitchen_processed_events_order_id ON kitchen_processed_events(order_id);

CREATE TABLE outbox (
    id UUID PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL REFERENCES kitchen_orders(id),
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_outbox_unpublished ON outbox(created_at, id) WHERE published_at IS NULL;
CREATE INDEX idx_outbox_published ON outbox(published_at, id) WHERE published_at IS NOT NULL;
