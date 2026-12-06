package com.awesomepizza.repository;

import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=none")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(OutboxRepository.class)
@Sql("/kitchen-test-cleanup.sql")
class OutboxRepositoryTest {
    @Autowired OutboxRepository repository;
    @Autowired TestEntityManager em;

    @Test
    void savesOutboxEvent() {
        var mapper = new ObjectMapper();
        var now = Instant.parse("2026-01-01T12:00:00Z");
        var order = new KitchenOrder(UUID.randomUUID().toString(), mapper.createArrayNode(), now, now);
        em.persistAndFlush(order);
        var event = new OutboxEvent(UUID.randomUUID(), order, "ORDER_CLAIMED", mapper.createObjectNode(), now);
        repository.save(event);
        em.clear();
        assertEquals("ORDER_CLAIMED", em.find(OutboxEvent.class, event.getId()).getEventType());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void requiresExistingTransaction() {
        assertThrows(IllegalTransactionStateException.class, () -> repository.save(null));
    }
}
