package com.awesomepizza.repository;

import com.awesomepizza.entity.KitchenOrder;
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
@Import(KitchenQueueRepository.class)
@Sql("/kitchen-test-cleanup.sql")
class KitchenQueueRepositoryTest {
    @Autowired KitchenQueueRepository repository;
    @Autowired TestEntityManager em;

    @Test
    void locksQueueAndLoadsAndUpdatesOrders() {
        repository.lockQueue();
        assertNull(repository.findNextOrder());
        assertFalse(repository.hasOrderInPreparation());
        var mapper = new ObjectMapper();
        var now = Instant.parse("2026-01-01T12:00:00Z");
        var order = new KitchenOrder(UUID.randomUUID().toString(), mapper.createArrayNode(), now, now);
        em.persistAndFlush(order);
        assertEquals(order.getId(), repository.findNextOrder().getId());
        assertEquals(1, repository.findWaitingOrders().size());
        order.claim(now);
        em.flush();
        em.clear();
        assertTrue(repository.hasOrderInPreparation());
        assertTrue(repository.findWaitingOrders().isEmpty());
        assertEquals(now, repository.findOrder(order.getId()).getClaimedAt());
        assertNull(repository.findOrder("missing"));
    }
}
