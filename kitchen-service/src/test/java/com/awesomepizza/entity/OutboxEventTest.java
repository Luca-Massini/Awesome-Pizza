package com.awesomepizza.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OutboxEventTest {
    @Test
    void startsUnpublishedWithConfirmationPayload() {
        var mapper = new ObjectMapper();
        var now = Instant.now();
        var order = new KitchenOrder(UUID.randomUUID().toString(), mapper.createArrayNode(), now, now);
        var id = UUID.randomUUID();
        var payload = mapper.createObjectNode().put("orderId", order.getId());
        var event = new OutboxEvent(id, order, "ORDER_CONFIRMED", payload, now);
        assertEquals(id, event.getId());
        assertSame(order, event.getOrder());
        assertEquals("ORDER_CONFIRMED", event.getEventType());
        assertEquals(payload, event.getPayload());
        assertEquals(now, event.getCreatedAt());
        assertNull(event.getPublishedAt());
    }
}
