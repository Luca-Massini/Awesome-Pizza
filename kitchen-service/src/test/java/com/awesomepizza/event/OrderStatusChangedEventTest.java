package com.awesomepizza.event;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.KitchenOrder;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderStatusChangedEventTest {
    @Test
    void createsOutboxEventForTransition() {
        var mapper = new ObjectMapper().findAndRegisterModules();
        var now = Instant.now();
        var order = new KitchenOrder(UUID.randomUUID().toString(), mapper.createArrayNode(), now, now);
        order.claim(now);
        var outbox = OrderStatusChangedEvent.toOutbox(order, now, mapper);
        assertNotNull(outbox.getId());
        assertEquals(order, outbox.getOrder());
        assertEquals("ORDER_CLAIMED", outbox.getEventType());
        assertEquals(now, outbox.getCreatedAt());
        assertEquals(order.getId(), outbox.getPayload().get("orderId").asText());
        assertEquals("IN_PREPARATION", outbox.getPayload().get("status").asText());
        assertFalse(outbox.getPayload().has("sequence"));
        assertThrows(IllegalArgumentException.class,
                () -> OrderStatusChangedEvent.toOutbox(
                        new KitchenOrder(UUID.randomUUID().toString(), mapper.createArrayNode(), now, now),
                        now, mapper));
    }
    @Test
    void serializesTransitionContractAndSelectsEventType() throws Exception {
        var id = UUID.randomUUID().toString();
        var now = Instant.now();
        var claimed = new OrderStatusChangedEvent(id, OrderStatus.IN_PREPARATION, now);
        assertEquals("ORDER_CLAIMED", claimed.eventType());
        var payload = new ObjectMapper().findAndRegisterModules().valueToTree(claimed);
        assertEquals(3, payload.size());
        assertEquals(id, payload.get("orderId").asText());
        assertEquals("IN_PREPARATION", payload.get("status").asText());
        assertFalse(payload.has("sequence"));
        assertNotNull(payload.get("occurredAt"));
        assertEquals("ORDER_COMPLETED", new OrderStatusChangedEvent(id, OrderStatus.COMPLETED, now).eventType());
        assertThrows(IllegalArgumentException.class,
                () -> new OrderStatusChangedEvent(id, OrderStatus.CONFIRMED, now));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderStatusChangedEvent("bad", OrderStatus.COMPLETED, now));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderStatusChangedEvent("1-1-1-1-1", OrderStatus.COMPLETED, now));
        assertThrows(NullPointerException.class,
                () -> new OrderStatusChangedEvent(id, OrderStatus.COMPLETED, null));
    }
}
