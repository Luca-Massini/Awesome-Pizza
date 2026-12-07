package com.awesomepizza.repository;

import com.awesomepizza.entity.ActiveOrder;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class OrderStatusRepository {
    private final EntityManager entityManager;

    public ActiveOrder findById(String orderId) {
        return entityManager.find(ActiveOrder.class, orderId);
    }

    public List<ActiveOrder> findByIds(Collection<String> orderIds) {
        return entityManager.createQuery("select o from ActiveOrder o where o.id in :ids", ActiveOrder.class)
                .setParameter("ids", orderIds)
                .getResultList();
    }
}
