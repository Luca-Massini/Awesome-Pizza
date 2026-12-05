package com.awesomepizza.entity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=none")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Sql("/order-test-data.sql")
class ActiveOrderItemTest {
    @Autowired TestEntityManager entityManager;

    @Test
    void persistsQuantityAndReferencesWithGeneratedId() {
        var order = new ActiveOrder(UUID.randomUUID().toString(), Instant.now());
        entityManager.persist(order);
        var pizza = entityManager.find(Pizzas.class, "Margherita");
        var item = new ActiveOrderItem(order, pizza, 3);
        entityManager.persistAndFlush(item);
        entityManager.clear();
        var stored = entityManager.find(ActiveOrderItem.class, item.getId());
        assertNotNull(stored.getId());
        assertEquals(3, stored.getQuantity());
        assertEquals(order.getId(), stored.getOrder().getId());
        assertEquals("Margherita", stored.getPizza().getName());
    }

    @Test
    void databaseRejectsNonPositiveQuantity() {
        var order = new ActiveOrder(UUID.randomUUID().toString(), Instant.now());
        entityManager.persist(order);
        var pizza = entityManager.find(Pizzas.class, "Margherita");
        assertThrows(RuntimeException.class,
                () -> entityManager.persistAndFlush(new ActiveOrderItem(order, pizza, 0)));
    }
}
