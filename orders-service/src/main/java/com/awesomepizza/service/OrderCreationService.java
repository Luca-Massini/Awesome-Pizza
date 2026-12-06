package com.awesomepizza.service;

import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.OrderAcceptedResponse;
import com.awesomepizza.dto.OrderItemRequest;
import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.Pizzas;
import com.awesomepizza.event.OrderCreatedEvent;
import com.awesomepizza.event.OrderCreatedEvent.PizzaSnapshot;
import com.awesomepizza.repository.OrderCreationRepository;
import com.awesomepizza.repository.OrderIdempotencyRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderCreationService {
    private final OrderCreationRepository repository;
    private final OrderIdempotencyRepository idempotencyRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public OrderAcceptedResponse create(UUID idempotencyKey, CreateOrderRequest request) {
        String payload = objectMapper.valueToTree(request).toString();
        var existing = idempotencyRepository.lock(idempotencyKey);
        Instant now = idempotencyRepository.currentTime();
        if (existing.expiresAt() != null && existing.expiresAt().isAfter(now)) {
            if (!existing.payload().equals(payload)) {
                throw new IdempotencyConflictException();
            }
            return new OrderAcceptedResponse(existing.orderId(), OrderStatus.PENDING_CONFIRMATION);
        }
        Map<String, Pizzas> catalog = loadAvailablePizzas(request.items());
        ActiveOrder order = createOrder(request.items(), catalog);
        OutboxEvent event = createOutboxEvent(order, request.items(), catalog);

        repository.save(order, event);
        idempotencyRepository.save(idempotencyKey, payload, order.getId(),
                idempotencyRepository.currentTime().plus(Duration.ofHours(3)));
        return new OrderAcceptedResponse(order.getId(), order.getStatus());
    }

    private Map<String, Pizzas> loadAvailablePizzas(List<OrderItemRequest> items) {
        List<String> names = items.stream()
                .map(OrderItemRequest::pizza)
                .distinct()
                .sorted()
                .toList();
        Map<String, Pizzas> catalog = new HashMap<>();
        repository.findPizzasForCreation(names).forEach(pizza -> catalog.put(pizza.getName(), pizza));

        for (String name : names) {
            Pizzas pizza = catalog.get(name);
            if (pizza == null) {
                throw new InvalidOrderException(InvalidOrderException.Reason.PIZZA_NOT_FOUND, name);
            }
            if (!pizza.isActive()) {
                throw new InvalidOrderException(InvalidOrderException.Reason.PIZZA_NOT_ON_MENU, name);
            }
        }
        return catalog;
    }

    private ActiveOrder createOrder(List<OrderItemRequest> items, Map<String, Pizzas> catalog) {
        ActiveOrder order = new ActiveOrder(UUID.randomUUID().toString(), Instant.now());
        for (OrderItemRequest item : items) {
            order.addItem(catalog.get(item.pizza()), item.quantity());
        }
        return order;
    }

    private OutboxEvent createOutboxEvent(
            ActiveOrder order, List<OrderItemRequest> items, Map<String, Pizzas> catalog) {
        List<PizzaSnapshot> snapshots = items.stream()
                .map(item -> createPizzaSnapshot(item, catalog.get(item.pizza())))
                .toList();
        OrderCreatedEvent payload = new OrderCreatedEvent(order.getId(), order.getCreatedAt(), snapshots);

        return new OutboxEvent(UUID.randomUUID(), order, "ORDER_CREATED",
                objectMapper.valueToTree(payload), order.getCreatedAt());
    }

    private PizzaSnapshot createPizzaSnapshot(OrderItemRequest item, Pizzas pizza) {
        return new PizzaSnapshot(pizza.getName(), item.quantity(), pizza.ingredientSnapshot());
    }
}
