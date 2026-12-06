package com.awesomepizza.entity;

import com.awesomepizza.dto.OrderStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class KitchenOrderTest {
    @Test
    void transitionsRequireCorrectStatusAndSetTimestamp() {
        var now = Instant.now();
        var order = new KitchenOrder(UUID.randomUUID().toString(), new ObjectMapper().createArrayNode(), now, now);
        assertThrows(IllegalStateException.class, () -> order.complete(now));
        assertThrows(NullPointerException.class, () -> order.claim(null));
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        order.claim(now);
        assertEquals(OrderStatus.IN_PREPARATION, order.getStatus());
        assertEquals(now, order.getClaimedAt());
        assertThrows(IllegalStateException.class, () -> order.claim(now));
        order.complete(now.plusSeconds(10));
        assertEquals(OrderStatus.COMPLETED, order.getStatus());
        assertEquals(now.plusSeconds(10), order.getCompletedAt());
        assertThrows(IllegalStateException.class, () -> order.complete(now));
    }
    @Test
    void startsConfirmedWithSnapshot() {
        var now = Instant.now();
        var created = now.minusSeconds(10);
        var id = UUID.randomUUID().toString();
        var pizzas = new ObjectMapper().createArrayNode();
        var order = new KitchenOrder(id, pizzas, created, now);
        assertEquals(id, order.getId());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(0, order.getVersion());
        assertEquals(pizzas, order.getPizzas());
        assertEquals(created, order.getCreatedAt());
        assertEquals(now, order.getConfirmedAt());
    }
}
