package com.awesomepizza.entity;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProcessedKitchenEventTest {
    @Test
    void preservesEventOrderAndTime() {
        var id = UUID.randomUUID();
        var now = Instant.now();
        var order = new ActiveOrder(UUID.randomUUID().toString(), now);
        var event = new ProcessedKitchenEvent(id, order, now);
        assertEquals(id, event.getId());
        assertSame(order, event.getOrder());
        assertEquals(now, event.getProcessedAt());
    }
}
