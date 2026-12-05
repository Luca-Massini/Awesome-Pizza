package com.awesomepizza.service;

import com.awesomepizza.event.OrderCreatedEvent;
import com.awesomepizza.event.OrderConfirmedEvent;
import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.ProcessedOrderEvent;
import com.awesomepizza.repository.OrderReceptionRepository;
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
public class OrderReceptionService {
    private final OrderReceptionRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void receive(UUID eventId, OrderCreatedEvent event) {
        // Un lock globale coordinerebbe gruppi diversi sullo stesso DB, ma bloccherebbe anche ordini distinti.
        // Qui i duplicati sono gestiti tramite eventId, vincoli univoci e retry.
        if (isAlreadyProcessed(eventId, event.orderId())) {
            log.info("Ignoring already processed event {} for order {}", eventId, event.orderId());
            return;
        }
        rejectExistingOrder(event.orderId());

        Instant confirmedAt = Instant.now();
        KitchenOrder order = new KitchenOrder(event.orderId(), objectMapper.valueToTree(event.pizzas()),
                event.createdAt(), confirmedAt);
        ProcessedOrderEvent processed = new ProcessedOrderEvent(eventId, order, confirmedAt);
        OutboxEvent confirmation = createConfirmation(order);
        repository.save(order, processed, confirmation);
    }

    private boolean isAlreadyProcessed(UUID eventId, String orderId) {
        ProcessedOrderEvent processed = repository.findProcessedEvent(eventId);
        if (processed == null) {
            return false;
        }
        if (!processed.getOrder().getId().equals(orderId)) {
            throw new IllegalArgumentException("Event ID already belongs to another order: " + eventId);
        }
        return true;
    }

    private void rejectExistingOrder(String orderId) {
        if (repository.findOrder(orderId) != null) {
            throw new IllegalArgumentException("Order already received with another event ID: " + orderId);
        }
    }

    private OutboxEvent createConfirmation(KitchenOrder order) {
        OrderConfirmedEvent event = new OrderConfirmedEvent(order.getId(), order.getConfirmedAt());
        return new OutboxEvent(UUID.randomUUID(), order, OrderConfirmedEvent.TYPE,
                objectMapper.valueToTree(event), order.getConfirmedAt());
    }
}
