package com.awesomepizza.repository;

import com.awesomepizza.entity.ActiveOrder;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OrderStatusRepository {
    private final EntityManager entityManager;

    public ActiveOrder findById(String orderId) {
        return entityManager.find(ActiveOrder.class, orderId);
    }
}
