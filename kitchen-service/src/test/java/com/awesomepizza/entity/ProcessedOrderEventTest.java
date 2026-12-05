package com.awesomepizza.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProcessedOrderEventTest {
    @Test
    void keepsIncomingEventIdAndOrderReference() {
        var now = Instant.now();
        var order = new KitchenOrder(UUID.randomUUID().toString(), new ObjectMapper().createArrayNode(), now, now);
        var id = UUID.randomUUID();
        var processed = new ProcessedOrderEvent(id, order, now);
        assertEquals(id, processed.getId());
        assertSame(order, processed.getOrder());
        assertEquals(now, processed.getProcessedAt());
    }
}
