package com.awesomepizza.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderCreatedEventTest {
    @Test
    void serializesCompleteSnapshotWithoutDependingOnKitchenCatalog() {
        var mapper = new ObjectMapper().findAndRegisterModules();
        var now = Instant.parse("2026-01-01T12:00:00Z");
        var event = new OrderCreatedEvent("order-1", now,
                List.of(new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Mozzarella"))));
        var json = mapper.valueToTree(event);
        assertEquals("order-1", json.get("orderId").asText());
        assertTrue(json.hasNonNull("createdAt"));
        assertEquals(1, json.get("pizzas").size());
        assertEquals("Margherita", json.at("/pizzas/0/name").asText());
        assertEquals(2, json.at("/pizzas/0/quantity").asInt());
        assertEquals("Mozzarella", json.at("/pizzas/0/ingredients/0").asText());
        assertEquals(now, event.createdAt());
    }
}
