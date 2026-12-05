package com.awesomepizza.service;

import com.awesomepizza.event.OrderCreatedEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderEventDecoder {
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public UUID decodeEventId(String eventId) {
        if (eventId == null || !UUID.fromString(eventId).toString().equalsIgnoreCase(eventId)) {
            throw new IllegalArgumentException("Event ID must be a canonical UUID");
        }
        return UUID.fromString(eventId);
    }

    public OrderCreatedEvent decode(String key, String eventType, String payload) {
        if (!OrderCreatedEvent.TYPE.equals(eventType)) {
            throw new IllegalArgumentException("Expected ORDER_CREATED event type");
        }
        OrderCreatedEvent event = readPayload(payload);
        if (event == null || !validator.validate(event).isEmpty()) {
            throw new IllegalArgumentException("Invalid ORDER_CREATED payload");
        }
        if (!event.orderId().equals(key)) {
            throw new IllegalArgumentException("Kafka key must match payload orderId");
        }
        return event;
    }

    private OrderCreatedEvent readPayload(String payload) {
        if (payload == null) {
            throw new IllegalArgumentException("Event payload is required");
        }
        try {
            return objectMapper.readValue(payload, OrderCreatedEvent.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid ORDER_CREATED JSON", exception);
        }
    }
}
