package com.awesomepizza.entity;

import com.awesomepizza.dto.OrderStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class KitchenOrderTest {
    @Test
    void startsConfirmedWithSnapshotAndSequenceOne() {
        var now = Instant.now();
        var created = now.minusSeconds(10);
        var id = UUID.randomUUID().toString();
        var pizzas = new ObjectMapper().createArrayNode();
        var order = new KitchenOrder(id, pizzas, created, now);
        assertEquals(id, order.getId());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(1, order.getSequence());
        assertEquals(0, order.getVersion());
        assertEquals(pizzas, order.getPizzas());
        assertEquals(created, order.getCreatedAt());
        assertEquals(now, order.getConfirmedAt());
    }
}
