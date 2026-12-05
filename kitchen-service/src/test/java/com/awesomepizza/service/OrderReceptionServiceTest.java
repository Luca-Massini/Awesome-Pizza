package com.awesomepizza.service;

import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.event.OrderCreatedEvent;
import com.awesomepizza.repository.OrderReceptionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
@Sql("/kitchen-test-cleanup.sql")
class OrderReceptionServiceTest {
    @Autowired OrderReceptionService service;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @MockitoSpyBean OrderReceptionRepository repository;

    @Test
    void commitsOrderDeduplicationAndConfirmationTogether() throws Exception {
        var eventId = UUID.randomUUID();
        var event = event();
        service.receive(eventId, event);

        assertCounts(1);
        assertEquals("CONFIRMED", jdbc.queryForObject("select status from kitchen_orders", String.class));
        assertEquals(1, jdbc.queryForObject("select sequence from kitchen_orders", Integer.class));
        assertEquals(event.orderId(), jdbc.queryForObject("select order_id from kitchen_processed_events", String.class));
        assertEquals(eventId, jdbc.queryForObject("select id from kitchen_processed_events", UUID.class));
        var order = ArgumentCaptor.forClass(KitchenOrder.class);
        var confirmation = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(order.capture(), any(), confirmation.capture());
        assertEquals(event.createdAt(), order.getValue().getCreatedAt());
        assertEquals(mapper.valueToTree(event.pizzas()), order.getValue().getPizzas());
        assertNotEquals(eventId, confirmation.getValue().getId());
        assertEquals("ORDER_CONFIRMED", confirmation.getValue().getEventType());
        assertNull(confirmation.getValue().getPublishedAt());
        var payload = mapper.readTree(jdbc.queryForObject("select payload from outbox", String.class));
        assertEquals(event.orderId(), payload.get("orderId").asText());
        assertEquals("CONFIRMED", payload.get("status").asText());
        assertEquals(1, payload.get("sequence").asInt());
        assertEquals(mapper.valueToTree(order.getValue().getConfirmedAt()), payload.get("occurredAt"));
    }

    @Test
    void repeatedDeliveryDoesNotDuplicateOrResetOrder() {
        var eventId = UUID.randomUUID();
        var event = event();
        service.receive(eventId, event);
        jdbc.update("update kitchen_orders set status='COMPLETED', sequence=3 where id=?", event.orderId());
        service.receive(eventId, event);
        assertCounts(1);
        assertEquals("COMPLETED", jdbc.queryForObject("select status from kitchen_orders", String.class));
    }

    @Test
    void concurrentDuplicateDeliveryCanBeRetriedAfterConstraintFailure() throws Exception {
        var eventId = UUID.randomUUID();
        var event = event();
        var start = new CountDownLatch(1);
        var checked = new CountDownLatch(2);
        doAnswer(invocation -> {
            Object order = invocation.callRealMethod();
            checked.countDown();
            assertTrue(checked.await(10, TimeUnit.SECONDS));
            return order;
        }).when(repository).findOrder(event.orderId());
        int failures = 0;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> { start.await(); service.receive(eventId, event); return null; });
            var second = executor.submit(() -> { start.await(); service.receive(eventId, event); return null; });
            start.countDown();
            for (var result : List.of(first, second)) {
                try {
                    result.get(15, TimeUnit.SECONDS);
                } catch (ExecutionException exception) {
                    assertInstanceOf(DataIntegrityViolationException.class, exception.getCause());
                    failures++;
                }
            }
        }
        assertEquals(1, failures);
        service.receive(eventId, event);
        assertCounts(1);
    }

    @Test
    void rejectsEventIdReusedForAnotherOrderAndOrderIdReusedForAnotherEvent() {
        var eventId = UUID.randomUUID();
        var event = event();
        service.receive(eventId, event);
        assertThrows(IllegalArgumentException.class, () -> service.receive(eventId, event()));
        assertThrows(IllegalArgumentException.class, () -> service.receive(UUID.randomUUID(), event));
        assertCounts(1);
    }

    @Test
    void outboxFailureRollsBackOrderAndProcessedEvent() {
        doAnswer(invocation -> {
            KitchenOrder order = invocation.getArgument(0);
            OutboxEvent confirmation = invocation.getArgument(2);
            new OrderReceptionRepository(entityManager).save(order, invocation.getArgument(1),
                    new OutboxEvent(confirmation.getId(), order, null,
                            confirmation.getPayload(), confirmation.getCreatedAt()));
            return null;
        }).when(repository).save(any(), any(), any());
        assertThrows(RuntimeException.class, () -> service.receive(UUID.randomUUID(), event()));
        assertCounts(0);
    }

    @Test
    void commitFailurePropagatesAndLeavesNoDeduplicationMarker() {
        doAnswer(invocation -> {
            invocation.callRealMethod();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void beforeCommit(boolean readOnly) {
                    throw new IllegalStateException("Commit failed");
                }
            });
            return null;
        }).when(repository).save(any(), any(), any());
        assertThrows(IllegalStateException.class, () -> service.receive(UUID.randomUUID(), event()));
        assertCounts(0);
    }

    @Test
    void receivesOrderWithoutQueueLockRow() {
        jdbc.update("delete from kitchen_queue_lock");
        try {
            service.receive(UUID.randomUUID(), event());
            assertCounts(1);
        } finally {
            jdbc.update("insert into kitchen_queue_lock(id) values(1)");
        }
    }

    private OrderCreatedEvent event() {
        return new OrderCreatedEvent(UUID.randomUUID().toString(), Instant.parse("2026-01-01T12:00:00Z"),
                List.of(new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Mozzarella"))));
    }

    private void assertCounts(int expected) {
        for (var table : List.of("kitchen_orders", "kitchen_processed_events", "outbox")) {
            assertEquals(expected, jdbc.queryForObject("select count(*) from " + table, Integer.class), table);
        }
    }
}
