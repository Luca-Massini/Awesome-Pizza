package com.awesomepizza.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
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
class OutboxEventTest {
    @Autowired TestEntityManager entityManager;

    @Test
    void persistsUnpublishedEventWithJsonPayloadAndOrderReference() {
        var now = Instant.parse("2026-01-01T12:00:00Z");
        var order = new ActiveOrder(UUID.randomUUID().toString(), now);
        entityManager.persist(order);
        var payload = new ObjectMapper().createObjectNode().put("orderId", order.getId());
        var event = new OutboxEvent(UUID.randomUUID(), order, "ORDER_CREATED", payload, now);
        entityManager.persistAndFlush(event);
        entityManager.clear();
        var stored = entityManager.find(OutboxEvent.class, event.getId());
        assertEquals(order.getId(), stored.getOrder().getId());
        assertEquals("ORDER_CREATED", stored.getEventType());
        assertEquals(payload, stored.getPayload());
        assertEquals(now, stored.getCreatedAt());
        assertNull(stored.getPublishedAt());
    }
}
