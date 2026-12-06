package com.awesomepizza.repository;

import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.ProcessedKitchenEvent;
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
@Import(KitchenEventRepository.class)
@Sql("/order-test-data.sql")
class KitchenEventRepositoryTest {
    @Autowired KitchenEventRepository repository;
    @Autowired TestEntityManager em;

    @Test
    void locksOrderAndStoresProcessedEvent() {
        var now = Instant.parse("2026-01-01T12:00:00Z");
        var order = new ActiveOrder(UUID.randomUUID().toString(), now);
        em.persistAndFlush(order);
        em.clear();
        var locked = repository.lockOrder(order.getId());
        assertNotNull(locked);
        var eventId = UUID.randomUUID();
        repository.saveProcessedEvent(new ProcessedKitchenEvent(eventId, locked, now));
        em.clear();
        assertEquals(order.getId(), repository.findProcessedEvent(eventId).getOrder().getId());
        assertNull(repository.findProcessedEvent(UUID.randomUUID()));
        assertNull(repository.lockOrder(UUID.randomUUID().toString()));
    }
}
