package com.awesomepizza.event;

import com.awesomepizza.dto.OrderStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record OrderConfirmedEvent(String orderId, OrderStatus status, Instant occurredAt, int sequence) {
    public static final String TYPE = "ORDER_CONFIRMED";

    public OrderConfirmedEvent {
        if (!UUID.fromString(orderId).toString().equalsIgnoreCase(orderId)) {
            throw new IllegalArgumentException("Order ID must be a canonical UUID");
        }
        Objects.requireNonNull(occurredAt, "Confirmation timestamp is required");
        if (status != OrderStatus.CONFIRMED || sequence != 1) {
            throw new IllegalArgumentException("Confirmation requires CONFIRMED status and sequence 1");
        }
    }

    public OrderConfirmedEvent(String orderId, Instant occurredAt) {
        this(orderId, OrderStatus.CONFIRMED, occurredAt, 1);
    }
}
