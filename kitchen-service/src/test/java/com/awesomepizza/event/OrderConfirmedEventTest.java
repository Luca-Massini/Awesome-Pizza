package com.awesomepizza.event;

import com.awesomepizza.dto.OrderStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderConfirmedEventTest {
    @Test
    void createsConfirmationWithSequenceOne() {
        var id = UUID.randomUUID().toString();
        var now = Instant.now();
        var event = new OrderConfirmedEvent(id, now);
        var json = new ObjectMapper().findAndRegisterModules().valueToTree(event);
        assertEquals(id, json.get("orderId").asText());
        assertEquals("CONFIRMED", json.get("status").asText());
        assertEquals(1, json.get("sequence").asInt());
        assertEquals(now, event.occurredAt());
        assertEquals("ORDER_CONFIRMED", OrderConfirmedEvent.TYPE);
    }

    @Test
    void rejectsInvalidConfirmationState() {
        var id = UUID.randomUUID().toString();
        assertThrows(IllegalArgumentException.class, () -> new OrderConfirmedEvent("bad", Instant.now()));
        assertThrows(NullPointerException.class, () -> new OrderConfirmedEvent(id, null));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderConfirmedEvent(id, OrderStatus.COMPLETED, Instant.now(), 1));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderConfirmedEvent(id, OrderStatus.CONFIRMED, Instant.now(), 2));
    }
}
