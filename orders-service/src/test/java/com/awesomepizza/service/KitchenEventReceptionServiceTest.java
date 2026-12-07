package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.consumer.KitchenOrderConsumer;
import com.awesomepizza.entity.ProcessedKitchenEvent;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.event.KitchenOrderEvent;
import com.awesomepizza.repository.KitchenEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
@Sql("/order-test-data.sql")
class KitchenEventReceptionServiceTest {
    @Autowired KitchenEventReceptionService service;
    @Autowired KitchenOrderConsumer consumer;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean KitchenEventRepository repository;

    @Test
    void consumerDecodesAndPersistsEventsIncludingLegacySequence() {
        String id = createOrder();
        for (String[] transition : new String[][] {
                {"ORDER_CONFIRMED", "CONFIRMED"},
                {"ORDER_CLAIMED", "IN_PREPARATION"},
                {"ORDER_COMPLETED", "COMPLETED"}}) {
            String payload = "{\"orderId\":\"" + id + "\",\"status\":\"" + transition[1]
                    + "\",\"occurredAt\":\"2026-01-01T12:00:00Z\",\"sequence\":1}";
            consumer.receive(id, UUID.randomUUID().toString(), transition[0], payload);
            assertEquals(transition[1], status(id));
        }
        assertEquals(3, countProcessed());
    }

    @Test
    void appliesAllTransitionsAndIgnoresReplayWithoutRegressing() {
        String id = createOrder();
        Instant now = Instant.parse("2026-01-01T12:00:00Z");
        UUID confirmed = UUID.randomUUID();
        service.receive(confirmed, event(id, OrderStatus.CONFIRMED, now));
        service.receive(UUID.randomUUID(), event(id, OrderStatus.IN_PREPARATION, now.plusSeconds(1)));
        service.receive(UUID.randomUUID(), event(id, OrderStatus.COMPLETED, now.plusSeconds(2)));
        service.receive(confirmed, event(id, OrderStatus.CONFIRMED, now));
        service.receive(UUID.randomUUID(), event(id, OrderStatus.IN_PREPARATION, now.plusSeconds(1)));
        assertEquals("COMPLETED", status(id));
        assertEquals(4, countProcessed());
        assertEquals(3, countStatusNotifications());
        assertEquals(now, timestamp(id, "confirmed_at"));
        assertEquals(now.plusSeconds(1), timestamp(id, "claimed_at"));
        assertEquals(now.plusSeconds(2), timestamp(id, "completed_at"));
    }

    @Test
    void rejectsSkippedStatesMissingOrdersAndReusedEventIds() {
        String id = createOrder();
        var firstId = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,
                () -> service.receive(firstId, event(id, OrderStatus.COMPLETED, Instant.now())));
        assertEquals("PENDING_CONFIRMATION", status(id));
        assertEquals(0, countProcessed());
        assertEquals(0, countStatusNotifications());
        assertThrows(IllegalArgumentException.class, () -> service.receive(UUID.randomUUID(),
                event(UUID.randomUUID().toString(), OrderStatus.CONFIRMED, Instant.now())));
        service.receive(firstId, event(id, OrderStatus.CONFIRMED, Instant.now()));
        String other = createOrder();
        assertThrows(IllegalArgumentException.class,
                () -> service.receive(firstId, event(other, OrderStatus.CONFIRMED, Instant.now())));
        assertEquals("PENDING_CONFIRMATION", status(other));
        assertEquals(1, countProcessed());
    }

    @Test
    void skippedCompletionCanBeProcessedAfterMissingTransition() {
        String id = createOrder();
        Instant time = Instant.parse("2026-01-01T12:00:00Z");
        service.receive(UUID.randomUUID(), event(id, OrderStatus.CONFIRMED, time));
        UUID completedId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class,
                () -> service.receive(completedId, event(id, OrderStatus.COMPLETED, time.plusSeconds(2))));
        assertEquals("CONFIRMED", status(id));
        assertNull(timestamp(id, "completed_at"));
        assertEquals(1, countProcessed());

        service.receive(UUID.randomUUID(), event(id, OrderStatus.IN_PREPARATION, time.plusSeconds(1)));
        service.receive(completedId, event(id, OrderStatus.COMPLETED, time.plusSeconds(2)));
        assertEquals("COMPLETED", status(id));
        assertEquals(time.plusSeconds(2), timestamp(id, "completed_at"));
        assertEquals(3, countProcessed());
    }

    @Test
    void sameStatusWithNewEventIdDoesNotOverwriteTransitionTime() {
        String id = createOrder();
        Instant time = Instant.parse("2026-01-01T12:00:00Z");
        service.receive(UUID.randomUUID(), event(id, OrderStatus.CONFIRMED, time));
        service.receive(UUID.randomUUID(), event(id, OrderStatus.CONFIRMED, time.plusSeconds(10)));

        assertEquals("CONFIRMED", status(id));
        assertEquals(time, timestamp(id, "confirmed_at"));
        assertEquals(2, countProcessed());
        assertEquals(1, countStatusNotifications());
        assertEquals(1L, jdbc.queryForObject("select version from active_orders where id=?", Long.class, id));
    }

    @Test
    void rollsBackStatusAndMarkerWhenCommitFails() {
        String id = createOrder();
        doAnswer(invocation -> {
            invocation.callRealMethod();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void beforeCommit(boolean readOnly) {
                    throw new IllegalStateException("Commit failed");
                }
            });
            return null;
        }).when(repository).saveProcessedEvent(any(ProcessedKitchenEvent.class));
        assertThrows(IllegalStateException.class,
                () -> service.receive(UUID.randomUUID(), event(id, OrderStatus.CONFIRMED, Instant.now())));
        assertEquals("PENDING_CONFIRMATION", status(id));
        assertNull(timestamp(id, "confirmed_at"));
        assertEquals(0, countProcessed());
        assertEquals(0, countStatusNotifications());
    }

    @Test
    void rollsBackStatusAndMarkerWhenOutboxSaveFails() {
        String id = createOrder();
        doThrow(new IllegalStateException("outbox unavailable")).when(repository).saveOutboxEvent(any(OutboxEvent.class));

        assertThrows(InvalidDataAccessApiUsageException.class,
                () -> service.receive(UUID.randomUUID(), event(id, OrderStatus.CONFIRMED, Instant.now())));
        assertEquals("PENDING_CONFIRMATION", status(id));
        assertEquals(0, countProcessed());
        assertEquals(0, countStatusNotifications());
    }

    @Test
    void concurrentDuplicateDeliveriesOnlyUpdateOnce() throws Exception {
        String id = createOrder();
        UUID eventId = UUID.randomUUID();
        var event = event(id, OrderStatus.CONFIRMED, Instant.now());
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> { start.await(); service.receive(eventId, event); return null; });
            var second = executor.submit(() -> { start.await(); service.receive(eventId, event); return null; });
            start.countDown();
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);
        }
        assertEquals("CONFIRMED", status(id));
        assertEquals(1, countProcessed());
        assertEquals(1, countStatusNotifications());
        assertEquals(1L, jdbc.queryForObject("select version from active_orders where id=?", Long.class, id));
    }

    private String createOrder() {
        String id = UUID.randomUUID().toString();
        jdbc.update("insert into active_orders (id, status, created_at, version) values (?, 'PENDING_CONFIRMATION', ?, 0)",
                id, java.sql.Timestamp.from(Instant.parse("2026-01-01T00:00:00Z")));
        return id;
    }

    private KitchenOrderEvent event(String id, OrderStatus status, Instant time) {
        return new KitchenOrderEvent(id, status, time);
    }

    private String status(String id) {
        return jdbc.queryForObject("select status from active_orders where id=?", String.class, id);
    }

    private int countProcessed() {
        return jdbc.queryForObject("select count(*) from processed_kitchen_events", Integer.class);
    }

    private int countStatusNotifications() {
        return jdbc.queryForObject("select count(*) from outbox where event_type='ORDER_STATUS_UPDATED'", Integer.class);
    }

    private Instant timestamp(String id, String column) {
        var timestamp = jdbc.queryForObject("select " + column + " from active_orders where id=?", java.sql.Timestamp.class, id);
        return timestamp == null ? null : timestamp.toInstant();
    }
}
