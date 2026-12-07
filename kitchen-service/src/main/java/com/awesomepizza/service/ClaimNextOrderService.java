package com.awesomepizza.service;

import com.awesomepizza.dto.ClaimedOrderResponse;
import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.event.OrderStatusChangedEvent;
import com.awesomepizza.repository.KitchenQueueRepository;
import com.awesomepizza.repository.OutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static com.awesomepizza.service.KitchenOrderException.Reason.ORDER_ALREADY_IN_PREPARATION;

@Service
@RequiredArgsConstructor
public class ClaimNextOrderService {
    private final KitchenQueueRepository repository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final KitchenOrderPizzaMapper pizzaMapper;

    @Transactional
    public ClaimedOrderResponse claimNext() {
        repository.lockQueue();
        if (repository.hasOrderInPreparation()) {
            throw new KitchenOrderException(ORDER_ALREADY_IN_PREPARATION, "An order is already in preparation");
        }
        KitchenOrder order = repository.findNextOrder();
        if (order == null) {
            return null;
        }
        Instant now = Instant.now();
        order.claim(now);
        outboxRepository.save(OrderStatusChangedEvent.toOutbox(order, now, objectMapper));
        return new ClaimedOrderResponse(order.getId(), order.getStatus(), pizzaMapper.toPizzaResponses(order));
    }
}
