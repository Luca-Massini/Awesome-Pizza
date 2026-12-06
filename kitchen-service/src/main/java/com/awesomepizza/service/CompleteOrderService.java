package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.PizzaioloOrderResponse;
import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.event.OrderStatusChangedEvent;
import com.awesomepizza.repository.KitchenQueueRepository;
import com.awesomepizza.repository.OutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static com.awesomepizza.service.KitchenOrderException.Reason.ORDER_NOT_FOUND;
import static com.awesomepizza.service.KitchenOrderException.Reason.ORDER_NOT_IN_PREPARATION;

@Service
@RequiredArgsConstructor
public class CompleteOrderService {
    private final KitchenQueueRepository repository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public PizzaioloOrderResponse complete(String orderId) {
        repository.lockQueue();
        KitchenOrder order = repository.findOrder(orderId);
        if (order == null) {
            throw new KitchenOrderException(ORDER_NOT_FOUND, "Order not found: " + orderId);
        }
        if (order.getStatus() == OrderStatus.COMPLETED) {
            return response(order);
        }
        if (order.getStatus() != OrderStatus.IN_PREPARATION) {
            throw new KitchenOrderException(ORDER_NOT_IN_PREPARATION, "Order is not in preparation: " + orderId);
        }
        Instant now = Instant.now();
        order.complete(now);
        outboxRepository.save(OrderStatusChangedEvent.toOutbox(order, now, objectMapper));
        return response(order);
    }

    private PizzaioloOrderResponse response(KitchenOrder order) {
        return new PizzaioloOrderResponse(order.getId(), order.getStatus());
    }
}
