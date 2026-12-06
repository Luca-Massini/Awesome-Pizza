package com.awesomepizza.repository;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.KitchenOrder;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class KitchenQueueRepository {
    private final EntityManager entityManager;

    public void lockQueue() {
        // Serializza claim e complete tra istanze: un solo ordine puo essere in preparazione.
        entityManager.createNativeQuery("select id from kitchen_queue_lock where id = 1 for update")
                .getSingleResult();
    }

    public List<KitchenOrder> findWaitingOrders() {
        return waitingQuery().getResultList();
    }

    public KitchenOrder findNextOrder() {
        return waitingQuery().setMaxResults(1).getResultStream().findFirst().orElse(null);
    }

    private TypedQuery<KitchenOrder> waitingQuery() {
        return entityManager.createQuery(
                "select o from KitchenOrder o where o.status = :status order by o.confirmedAt, o.id",
                KitchenOrder.class).setParameter("status", OrderStatus.CONFIRMED);
    }

    public boolean hasOrderInPreparation() {
        return entityManager.createQuery(
                "select count(o) from KitchenOrder o where o.status = :status", Long.class)
                .setParameter("status", OrderStatus.IN_PREPARATION).getSingleResult() > 0;
    }

    public KitchenOrder findOrder(String orderId) {
        return entityManager.find(KitchenOrder.class, orderId);
    }

}
