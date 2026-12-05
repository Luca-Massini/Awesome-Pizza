package com.awesomepizza.event;

import java.time.Instant;
import java.util.List;

public record OrderCreatedEvent(String orderId, Instant createdAt, List<PizzaSnapshot> pizzas) {
    public record PizzaSnapshot(String name, int quantity, List<String> ingredients) {
    }
}
