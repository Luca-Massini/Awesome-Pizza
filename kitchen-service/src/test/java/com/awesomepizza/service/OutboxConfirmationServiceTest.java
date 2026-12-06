package com.awesomepizza.service;

import com.awesomepizza.consumer.OutboxConfirmationConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Sql("/kitchen-test-cleanup.sql")
class OutboxConfirmationServiceTest {
    @Autowired OutboxConfirmationConsumer consumer;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transaction;
    @Autowired KafkaListenerEndpointRegistry registry;

    @Test
    void recordsObservationOnceAndLeavesOutboxUnchanged() {
        var eventId = createOutbox();
        consumer.receive(eventId.toString(), "order-1", "ORDER_CONFIRMED");
        var observed = jdbc.queryForObject("select observed_at from outbox_publication_confirmations", java.sql.Timestamp.class);
        consumer.receive(eventId.toString(), "order-1", "ORDER_CONFIRMED");
        assertEquals(1, countConfirmations());
        assertNotNull(observed);
        assertEquals(observed, jdbc.queryForObject("select observed_at from outbox_publication_confirmations", java.sql.Timestamp.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from outbox", Integer.class));
    }

    @Test
    void rejectsInvalidOrUnmatchedHeadersWithoutConfirmation() {
        var eventId = createOutbox();
        assertThrows(IllegalArgumentException.class, () -> consumer.receive(null, "order-1", "ORDER_CONFIRMED"));
        assertThrows(IllegalArgumentException.class, () -> consumer.receive("1-1-1-1-1", "order-1", "ORDER_CONFIRMED"));
        assertThrows(InvalidDataAccessApiUsageException.class, () -> consumer.receive(eventId.toString(), "other", "ORDER_CONFIRMED"));
        assertThrows(InvalidDataAccessApiUsageException.class, () -> consumer.receive(eventId.toString(), "order-1", "OTHER"));
        assertThrows(InvalidDataAccessApiUsageException.class, () -> consumer.receive(UUID.randomUUID().toString(), "order-1", "ORDER_CONFIRMED"));
        assertEquals(0, countConfirmations());
    }

    @Test
    void rollsBackConfirmationAndCanRetry() {
        var eventId = createOutbox();
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            consumer.receive(eventId.toString(), "order-1", "ORDER_CONFIRMED");
            throw new IllegalStateException("rollback");
        }));
        assertEquals(0, countConfirmations());
        consumer.receive(eventId.toString(), "order-1", "ORDER_CONFIRMED");
        assertEquals(1, countConfirmations());
    }

    @Test
    void concurrentRedeliveriesCreateOneConfirmation() throws Exception {
        var eventId = createOutbox();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> { start.await(); consumer.receive(eventId.toString(), "order-1", "ORDER_CONFIRMED"); return null; });
            var second = executor.submit(() -> { start.await(); consumer.receive(eventId.toString(), "order-1", "ORDER_CONFIRMED"); return null; });
            start.countDown();
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);
        }
        assertEquals(1, countConfirmations());
    }

    @Test
    void listenerUsesSeparateGroupAndRecordAcknowledgement() {
        var listener = registry.getListenerContainer("kitchen-outbox-confirmations");
        assertNotNull(listener);
        assertFalse(listener.isRunning());
        assertEquals("awesome-pizza-kitchen-outbox-confirmations", listener.getContainerProperties().getGroupId());
        assertEquals(ContainerProperties.AckMode.RECORD, listener.getContainerProperties().getAckMode());
    }

    private UUID createOutbox() {
        var id = UUID.randomUUID();
        jdbc.update("insert into kitchen_orders (id, status, pizzas, created_at, confirmed_at, version) values ('order-1', 'CONFIRMED', '[]', current_timestamp, current_timestamp, 0)");
        jdbc.update("insert into outbox (id, order_id, event_type, payload, created_at) values (?, 'order-1', 'ORDER_CONFIRMED', '{}', current_timestamp)", id);
        return id;
    }

    private int countConfirmations() {
        return jdbc.queryForObject("select count(*) from outbox_publication_confirmations", Integer.class);
    }
}
