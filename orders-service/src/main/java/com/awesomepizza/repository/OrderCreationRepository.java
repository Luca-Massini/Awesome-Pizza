package com.awesomepizza.repository;

import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.Pizzas;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class OrderCreationRepository {
    private final EntityManager entityManager;

    public List<Pizzas> findPizzasForCreation(Collection<String> names) {
        entityManager.createNativeQuery(
                        "select name from pizzas where name in (:names) order by name for share")
                .setParameter("names", names)
                .getResultList();
        entityManager.createNativeQuery(
                        "select pizza_name from pizza_ingredients where pizza_name in (:names) "
                                + "order by pizza_name for share")
                .setParameter("names", names)
                .getResultList();
        return entityManager.createQuery(
                        "select p from Pizzas p where p.name in :names order by p.name", Pizzas.class)
                .setParameter("names", names)
                .getResultList();
    }

    public void save(ActiveOrder order, OutboxEvent event) {
        entityManager.persist(order);
        entityManager.persist(event);
        entityManager.flush();
    }
}
