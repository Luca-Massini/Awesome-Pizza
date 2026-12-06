package com.awesomepizza.event;

import com.awesomepizza.dto.OrderStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record OrderConfirmedEvent(String orderId, OrderStatus status, Instant occurredAt) {
    public static final String TYPE = "ORDER_CONFIRMED";

    public OrderConfirmedEvent {
        if (!UUID.fromString(orderId).toString().equalsIgnoreCase(orderId)) {
            throw new IllegalArgumentException("Order ID must be a canonical UUID");
        }
        Objects.requireNonNull(occurredAt, "Confirmation timestamp is required");
        if (status != OrderStatus.CONFIRMED) {
            throw new IllegalArgumentException("Confirmation requires CONFIRMED status");
        }
    }

    public OrderConfirmedEvent(String orderId, Instant occurredAt) {
        this(orderId, OrderStatus.CONFIRMED, occurredAt);
    }
}
