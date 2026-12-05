package com.awesomepizza.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderEventDecoderTest {
    private final ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    private final OrderEventDecoder decoder = new OrderEventDecoder(
            new ObjectMapper().findAndRegisterModules(), factory.getValidator());
    private final String orderId = UUID.randomUUID().toString();

    @AfterEach
    void closeValidator() {
        factory.close();
    }

    @Test
    void decodesRealDebeziumJsonAndHeaders() {
        var eventId = UUID.randomUUID();
        assertEquals(eventId, decoder.decodeEventId(eventId.toString()));
        var event = decoder.decode(orderId, "ORDER_CREATED", payload(2));
        assertEquals(orderId, event.orderId());
        assertEquals("Margherita", event.pizzas().getFirst().name());
        assertEquals(2, event.pizzas().getFirst().quantity());
    }

    @Test
    void rejectsMissingOrInvalidHeadersAndMismatchedKey() {
        assertThrows(IllegalArgumentException.class, () -> decoder.decodeEventId(null));
        assertThrows(IllegalArgumentException.class, () -> decoder.decodeEventId("invalid"));
        assertThrows(IllegalArgumentException.class, () -> decoder.decodeEventId("1-1-1-1-1"));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(orderId, null, payload(2)));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(orderId, "OTHER", payload(2)));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(null, "ORDER_CREATED", payload(2)));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode("other", "ORDER_CREATED", payload(2)));
    }

    @Test
    void rejectsMalformedNullOrInvalidPayloads() {
        for (String json : new String[] {null, "null", "bad json", "{}", payload(0), payload(-1),
                payload(1).replace("\"Margherita\"", "\" \""),
                payload(1).replace("\"pizzas\":[", "\"pizzas\":[null,"),
                payload(1).replace("\"2026-01-01T12:00:00Z\"", "null"),
                payload(1).replace("\"Mozzarella\"", "null")}) {
            assertThrows(IllegalArgumentException.class, () -> decoder.decode(orderId, "ORDER_CREATED", json));
        }
    }

    private String payload(int quantity) {
        return """
                {"orderId":"%s","createdAt":"2026-01-01T12:00:00Z",
                 "pizzas":[{"name":"Margherita","quantity":%d,"ingredients":["Mozzarella"]}]}
                """.formatted(orderId, quantity);
    }
}
