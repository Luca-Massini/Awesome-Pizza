package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.ProcessedKitchenEvent;
import com.awesomepizza.event.KitchenOrderEvent;
import com.awesomepizza.repository.KitchenEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class KitchenEventReceptionService {
    private final KitchenEventRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void receive(UUID eventId, KitchenOrderEvent event) {
        ActiveOrder order = lockOrder(event.orderId());
        if (isAlreadyProcessed(eventId, event.orderId())) {
            log.info("Ignoring already processed kitchen event {} for order {}", eventId, event.orderId());
            return;
        }
        boolean changed = applyStatus(order, event);
        repository.saveProcessedEvent(new ProcessedKitchenEvent(eventId, order, Instant.now()));
        if (changed) {
            var status = new OrderStatusResponse(order.getId(), order.getStatus());
            repository.saveOutboxEvent(new OutboxEvent(UUID.randomUUID(), order, "ORDER_STATUS_UPDATED",
                    objectMapper.valueToTree(status), Instant.now()));
        }
    }

    private ActiveOrder lockOrder(String orderId) {
        ActiveOrder order = repository.lockOrder(orderId);
        if (order == null) {
            throw new IllegalArgumentException("Order not found: " + orderId);
        }
        return order;
    }

    private boolean isAlreadyProcessed(UUID eventId, String orderId) {
        var processed = repository.findProcessedEvent(eventId);
        if (processed == null) {
            return false;
        }
        if (!processed.getOrder().getId().equals(orderId)) {
            throw new IllegalArgumentException("Event ID already belongs to another order: " + eventId);
        }
        return true;
    }

    private boolean applyStatus(ActiveOrder order, KitchenOrderEvent event) {
        int current = stage(order.getStatus());
        int incoming = stage(event.status());
        if (incoming > current + 1) {
            throw new IllegalArgumentException("Kitchen event skips an order status: " + event.orderId());
        }
        if (incoming > current) {
            order.applyKitchenStatus(event.status(), event.occurredAt());
            return true;
        } else {
            log.info("Ignoring stale kitchen status {} for order {}", event.status(), event.orderId());
            return false;
        }
    }

    private int stage(OrderStatus status) {
        return switch (status) {
            case PENDING_CONFIRMATION -> 0;
            case CONFIRMED -> 1;
            case IN_PREPARATION -> 2;
            case COMPLETED -> 3;
        };
    }
}
