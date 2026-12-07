package com.awesomepizza.entity;

import com.awesomepizza.dto.OrderStatus;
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
class ActiveOrderTest {
    @Autowired TestEntityManager entityManager;

    @Test
    void persistsInitialStateAndCascadesItems() {
        var now = Instant.parse("2026-01-01T12:00:00Z");
        var order = new ActiveOrder(UUID.randomUUID().toString(), now);
        order.addItem(entityManager.find(Pizzas.class, "Margherita"), 2);
        entityManager.persistAndFlush(order);
        entityManager.clear();

        var stored = entityManager.find(ActiveOrder.class, order.getId());
        assertEquals(OrderStatus.PENDING_CONFIRMATION, stored.getStatus());
        assertEquals(now, stored.getCreatedAt());
        assertEquals(0, stored.getVersion());
        assertEquals(1, stored.getItems().size());
        assertEquals(2, stored.getItems().getFirst().getQuantity());
        assertEquals(stored, stored.getItems().getFirst().getOrder());
    }

    @Test
    void rejectsInvalidTransitionsWithoutChangingStateOrTimestamps() {
        var order = new ActiveOrder(UUID.randomUUID().toString(), Instant.EPOCH);
        var time = Instant.parse("2026-01-01T12:00:00Z");

        assertThrows(IllegalArgumentException.class, () -> order.applyKitchenStatus(OrderStatus.IN_PREPARATION, time));
        assertThrows(IllegalArgumentException.class, () -> order.applyKitchenStatus(OrderStatus.COMPLETED, time));
        assertThrows(NullPointerException.class, () -> order.applyKitchenStatus(OrderStatus.CONFIRMED, null));
        assertEquals(OrderStatus.PENDING_CONFIRMATION, order.getStatus());
        assertNull(order.getConfirmedAt());
        assertNull(order.getClaimedAt());
        assertNull(order.getCompletedAt());

        assertThrows(IllegalArgumentException.class,
                () -> order.applyKitchenStatus(OrderStatus.PENDING_CONFIRMATION, time));
        order.applyKitchenStatus(OrderStatus.CONFIRMED, time);
        assertThrows(IllegalArgumentException.class, () -> order.applyKitchenStatus(OrderStatus.COMPLETED, time));
        assertThrows(IllegalArgumentException.class, () -> order.applyKitchenStatus(OrderStatus.CONFIRMED, time));
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(time, order.getConfirmedAt());
        assertNull(order.getClaimedAt());
        assertNull(order.getCompletedAt());
        assertThrows(NullPointerException.class, () -> order.applyKitchenStatus(OrderStatus.IN_PREPARATION, null));
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        order.applyKitchenStatus(OrderStatus.IN_PREPARATION, time);
        assertThrows(NullPointerException.class, () -> order.applyKitchenStatus(OrderStatus.COMPLETED, null));
        assertEquals(OrderStatus.IN_PREPARATION, order.getStatus());
        assertNull(order.getCompletedAt());
    }
}
