package com.awesomepizza.repository;

import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.ProcessedKitchenEvent;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class KitchenEventRepository {
    private final EntityManager entityManager;

    public ActiveOrder lockOrder(String orderId) {
        return entityManager.find(ActiveOrder.class, orderId, LockModeType.PESSIMISTIC_WRITE);
    }

    public ProcessedKitchenEvent findProcessedEvent(UUID eventId) {
        return entityManager.find(ProcessedKitchenEvent.class, eventId);
    }

    public void saveProcessedEvent(ProcessedKitchenEvent event) {
        entityManager.persist(event);
        entityManager.flush();
    }

    public void saveOutboxEvent(OutboxEvent event) {
        entityManager.persist(event);
    }
}
