package com.awesomepizza.event;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record OrderStatusChangedEvent(String orderId, OrderStatus status, Instant occurredAt) {
    public OrderStatusChangedEvent {
        if (!UUID.fromString(orderId).toString().equalsIgnoreCase(orderId)) {
            throw new IllegalArgumentException("Order ID must be a canonical UUID");
        }
        Objects.requireNonNull(occurredAt, "Transition timestamp is required");
        if (status != OrderStatus.IN_PREPARATION && status != OrderStatus.COMPLETED) {
            throw new IllegalArgumentException("Invalid order transition status");
        }
    }

    public String eventType() {
        return status == OrderStatus.IN_PREPARATION ? "ORDER_CLAIMED" : "ORDER_COMPLETED";
    }

    public static OutboxEvent toOutbox(KitchenOrder order, Instant occurredAt, ObjectMapper objectMapper) {
        var event = new OrderStatusChangedEvent(order.getId(), order.getStatus(), occurredAt);
        return new OutboxEvent(UUID.randomUUID(), order, event.eventType(),
                objectMapper.valueToTree(event), occurredAt);
    }
}
