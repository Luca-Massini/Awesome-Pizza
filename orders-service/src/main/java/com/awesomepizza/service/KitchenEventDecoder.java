package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.event.KitchenOrderEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class KitchenEventDecoder {
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public DecodedEvent decode(String key, String eventId, String eventType, String payload) {
        UUID id = parseId(eventId);
        OrderStatus expectedStatus = switch (eventType == null ? "" : eventType) {
            case "ORDER_CONFIRMED" -> OrderStatus.CONFIRMED;
            case "ORDER_CLAIMED" -> OrderStatus.IN_PREPARATION;
            case "ORDER_COMPLETED" -> OrderStatus.COMPLETED;
            default -> throw new IllegalArgumentException("Unsupported kitchen event type: " + eventType);
        };
        KitchenOrderEvent event = readPayload(payload);
        if (event == null || !validator.validate(event).isEmpty()) {
            throw new IllegalArgumentException("Invalid kitchen event payload");
        }
        if (!event.orderId().equals(key) || event.status() != expectedStatus) {
            throw new IllegalArgumentException("Kitchen event key or status does not match");
        }
        return new DecodedEvent(id, event);
    }

    private UUID parseId(String eventId) {
        if (eventId == null || !UUID.fromString(eventId).toString().equalsIgnoreCase(eventId)) {
            throw new IllegalArgumentException("Event ID must be a canonical UUID");
        }
        return UUID.fromString(eventId);
    }

    private KitchenOrderEvent readPayload(String payload) {
        if (payload == null) {
            throw new IllegalArgumentException("Kitchen event payload is required");
        }
        try {
            return objectMapper.readValue(payload, KitchenOrderEvent.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid kitchen event JSON", exception);
        }
    }

    public record DecodedEvent(UUID eventId, KitchenOrderEvent event) {}
}
