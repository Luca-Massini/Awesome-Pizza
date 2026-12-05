package com.awesomepizza.repository;

import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.ProcessedOrderEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=none")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(OrderReceptionRepository.class)
@Sql("/kitchen-test-cleanup.sql")
class OrderReceptionRepositoryTest {
    @Autowired OrderReceptionRepository repository;
    @Autowired TestEntityManager em;

    @Test
    void savesAndLoadsOrderAndProcessedEvent() {
        var mapper = new ObjectMapper();
        var now = Instant.parse("2026-01-01T12:00:00Z");
        var order = new KitchenOrder(UUID.randomUUID().toString(), mapper.createArrayNode(), now, now);
        var processed = new ProcessedOrderEvent(UUID.randomUUID(), order, now);
        var outbox = new OutboxEvent(UUID.randomUUID(), order, "ORDER_CONFIRMED", mapper.createObjectNode(), now);
        repository.save(order, processed, outbox);
        em.clear();
        assertEquals(order.getId(), repository.findOrder(order.getId()).getId());
        assertEquals(order.getId(), repository.findProcessedEvent(processed.getId()).getOrder().getId());
        assertNotNull(em.find(OutboxEvent.class, outbox.getId()));
        assertNull(repository.findProcessedEvent(UUID.randomUUID()));
        assertNull(repository.findOrder(UUID.randomUUID().toString()));
    }

}
