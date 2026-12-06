package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class KitchenEventDecoderTest {
    private final KitchenEventDecoder decoder = new KitchenEventDecoder(
            new ObjectMapper().findAndRegisterModules(), Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void acceptsCurrentAndLegacyPayloads() {
        String orderId = UUID.randomUUID().toString();
        String eventId = UUID.randomUUID().toString();
        for (var item : new String[][] {
                {"ORDER_CONFIRMED", "CONFIRMED"},
                {"ORDER_CLAIMED", "IN_PREPARATION"},
                {"ORDER_COMPLETED", "COMPLETED"}}) {
            for (String legacy : new String[] {"", ",\"sequence\":1"}) {
                var decoded = decoder.decode(orderId, eventId, item[0],
                        payload(orderId, item[1], "\"2026-01-01T12:00:00Z\"", legacy));
                assertEquals(UUID.fromString(eventId), decoded.eventId());
                assertEquals(OrderStatus.valueOf(item[1]), decoded.event().status());
            }
        }
    }

    @Test
    void rejectsMalformedAndInconsistentMessages() {
        String id = UUID.randomUUID().toString();
        String eventId = UUID.randomUUID().toString();
        String valid = payload(id, "CONFIRMED", "\"2026-01-01T12:00:00Z\"", "");
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, null, "ORDER_CONFIRMED", valid));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, "bad", "ORDER_CONFIRMED", valid));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, "1-1-1-1-1", "ORDER_CONFIRMED", valid));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, eventId, null, valid));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, eventId, "ORDER_CLAIMED", valid));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(null, eventId, "ORDER_CONFIRMED", valid));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode("other", eventId, "ORDER_CONFIRMED", valid));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, eventId, "ORDER_CONFIRMED", null));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, eventId, "ORDER_CONFIRMED", "null"));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, eventId, "ORDER_CONFIRMED", "{"));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, eventId, "ORDER_CONFIRMED",
                payload("bad", "CONFIRMED", "\"2026-01-01T12:00:00Z\"", "")));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, eventId, "ORDER_CONFIRMED",
                payload(id, "CONFIRMED", "null", "")));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(id, eventId, "ORDER_CONFIRMED",
                payload(id, "UNKNOWN", "\"2026-01-01T12:00:00Z\"", "")));
    }

    private String payload(String id, String status, String time, String extra) {
        return "{\"orderId\":\"" + id + "\",\"status\":\"" + status + "\",\"occurredAt\":" + time + extra + "}";
    }
}
