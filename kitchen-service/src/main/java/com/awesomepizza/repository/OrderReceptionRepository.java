package com.awesomepizza.repository;

import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.ProcessedOrderEvent;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class OrderReceptionRepository {
    private final EntityManager entityManager;

    public ProcessedOrderEvent findProcessedEvent(UUID eventId) {
        return entityManager.find(ProcessedOrderEvent.class, eventId);
    }

    public KitchenOrder findOrder(String orderId) {
        return entityManager.find(KitchenOrder.class, orderId);
    }

    public void save(KitchenOrder order, ProcessedOrderEvent processedEvent, OutboxEvent confirmation) {
        entityManager.persist(order);
        entityManager.persist(processedEvent);
        entityManager.persist(confirmation);
        entityManager.flush();
    }
}
