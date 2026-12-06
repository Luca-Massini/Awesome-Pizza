package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.event.OrderCreatedEvent;
import com.awesomepizza.repository.OutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.util.AopTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@ActiveProfiles("test")
@Sql("/kitchen-test-cleanup.sql")
class KitchenQueueWorkflowTest {
    @Autowired GetKitchenQueueService queueService;
    @Autowired ClaimNextOrderService claimService;
    @Autowired CompleteOrderService completeService;
    @Autowired OrderReceptionService reception;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @MockitoSpyBean OutboxRepository outboxRepository;

    @Test
    void queueUsesConfirmationTimeThenIdAndExcludesClaimedAndCompleted() {
        receive("00000000-0000-0000-0000-000000000002");
        receive("00000000-0000-0000-0000-000000000001");
        jdbc.update("update kitchen_orders set confirmed_at = ?", java.sql.Timestamp.from(Instant.EPOCH));
        assertEquals(List.of("00000000-0000-0000-0000-000000000001",
                "00000000-0000-0000-0000-000000000002"),
                queueService.getOrders().stream().map(o -> o.orderId()).toList());
        var claimed = claimService.claimNext();
        assertEquals(2, claimed.pizzas().get(0).quantity());
        assertEquals(List.of("Mozzarella"), claimed.pizzas().get(0).ingredients());
        assertEquals(1, queueService.getOrders().size());
        completeService.complete(claimed.orderId());
        assertEquals(1, queueService.getOrders().size());
        assertEquals("00000000-0000-0000-0000-000000000002", claimService.claimNext().orderId());
    }

    @Test
    void earlierConfirmationTakesPriorityOverOrderId() {
        String earlierId = "00000000-0000-0000-0000-000000000002";
        String laterId = "00000000-0000-0000-0000-000000000001";
        receive(laterId);
        receive(earlierId);
        jdbc.update("update kitchen_orders set confirmed_at = ? where id = ?",
                java.sql.Timestamp.from(Instant.parse("2026-01-01T00:00:00Z")), earlierId);
        jdbc.update("update kitchen_orders set confirmed_at = ? where id = ?",
                java.sql.Timestamp.from(Instant.parse("2026-01-02T00:00:00Z")), laterId);

        assertEquals(List.of(earlierId, laterId),
                queueService.getOrders().stream().map(o -> o.orderId()).toList());
        assertEquals(earlierId, claimService.claimNext().orderId());
    }

    @Test
    void transitionsAndOutboxCommitTogetherAndRepeatedCompletionDoesNotPublishAgain() throws Exception {
        var id = receive(UUID.randomUUID().toString());
        assertEquals(OrderStatus.IN_PREPARATION, claimService.claimNext().status());
        assertNotNull(jdbc.queryForObject("select claimed_at from kitchen_orders", java.sql.Timestamp.class));
        assertEquals(OrderStatus.COMPLETED, completeService.complete(id).status());
        var completedAt = jdbc.queryForObject("select completed_at from kitchen_orders", java.sql.Timestamp.class);
        assertNotNull(completedAt);
        completeService.complete(id);
        assertEquals(completedAt, jdbc.queryForObject("select completed_at from kitchen_orders", java.sql.Timestamp.class));
        assertEquals(List.of("ORDER_CONFIRMED", "ORDER_CLAIMED", "ORDER_COMPLETED"),
                jdbc.queryForList("select event_type from outbox order by created_at", String.class));
        assertEquals(3, jdbc.queryForObject("select count(distinct id) from outbox", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from outbox where published_at is not null", Integer.class));
        for (var type : List.of("ORDER_CLAIMED", "ORDER_COMPLETED")) {
            var payload = mapper.readTree(jdbc.queryForObject(
                    "select payload from outbox where event_type = ?", String.class, type));
            assertEquals(id, payload.get("orderId").asText());
            assertEquals(type.equals("ORDER_CLAIMED") ? "IN_PREPARATION" : "COMPLETED",
                    payload.get("status").asText());
            assertFalse(payload.has("sequence"));
            assertTrue(payload.hasNonNull("occurredAt"));
        }
    }

    @Test
    void emptyQueueAndInvalidTransitionsAreHandled() {
        assertTrue(queueService.getOrders().isEmpty());
        assertNull(claimService.claimNext());
        assertEquals(KitchenOrderException.Reason.ORDER_NOT_FOUND,
                assertThrows(KitchenOrderException.class, () -> completeService.complete("missing")).reason());
        var id = receive(UUID.randomUUID().toString());
        assertEquals(KitchenOrderException.Reason.ORDER_NOT_IN_PREPARATION,
                assertThrows(KitchenOrderException.class, () -> completeService.complete(id)).reason());
        claimService.claimNext();
        assertEquals(KitchenOrderException.Reason.ORDER_ALREADY_IN_PREPARATION,
                assertThrows(KitchenOrderException.class, claimService::claimNext).reason());
    }

    @Test
    void outboxFailureRollsBackBothClaimAndCompletion() {
        var id = receive(UUID.randomUUID().toString());
        failAfterOutboxWrite();
        assertThrows(InvalidDataAccessApiUsageException.class, claimService::claimNext);
        assertEquals("CONFIRMED", jdbc.queryForObject("select status from kitchen_orders", String.class));
        assertNull(jdbc.queryForObject("select claimed_at from kitchen_orders", java.sql.Timestamp.class));
        org.mockito.Mockito.doCallRealMethod().when(outboxTarget()).save(any());
        claimService.claimNext();
        failAfterOutboxWrite();
        assertThrows(InvalidDataAccessApiUsageException.class, () -> completeService.complete(id));
        assertEquals("IN_PREPARATION", jdbc.queryForObject("select status from kitchen_orders", String.class));
        assertNull(jdbc.queryForObject("select completed_at from kitchen_orders", java.sql.Timestamp.class));
        assertEquals(2, jdbc.queryForObject("select count(*) from outbox", Integer.class));
    }

    @Test
    void concurrentClaimsAllowOnlyOneOrderInPreparation() throws Exception {
        receive(UUID.randomUUID().toString());
        receive(UUID.randomUUID().toString());
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Boolean> claim = () -> {
                start.await();
                try {
                    claimService.claimNext();
                    return true;
                } catch (KitchenOrderException exception) {
                    assertEquals(KitchenOrderException.Reason.ORDER_ALREADY_IN_PREPARATION, exception.reason());
                    return false;
                }
            };
            var first = executor.submit(claim);
            var second = executor.submit(claim);
            start.countDown();
            assertNotEquals(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
        }
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from kitchen_orders where status='IN_PREPARATION'", Integer.class));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from outbox where event_type='ORDER_CLAIMED'", Integer.class));
    }

    @Test
    void missingQueueLockFailsWithoutChangingOrder() {
        receive(UUID.randomUUID().toString());
        jdbc.update("delete from kitchen_queue_lock");
        try {
            assertThrows(RuntimeException.class, claimService::claimNext);
            assertEquals("CONFIRMED", jdbc.queryForObject("select status from kitchen_orders", String.class));
        } finally {
            jdbc.update("insert into kitchen_queue_lock(id) values(1)");
        }

    }

    @Test
    void concurrentCompletionsPublishOnlyOneEvent() throws Exception {
        var id = receive(UUID.randomUUID().toString());
        claimService.claimNext();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<OrderStatus> complete = () -> {
                start.await();
                return completeService.complete(id).status();
            };
            var first = executor.submit(complete);
            var second = executor.submit(complete);
            start.countDown();
            assertEquals(OrderStatus.COMPLETED, first.get(15, TimeUnit.SECONDS));
            assertEquals(OrderStatus.COMPLETED, second.get(15, TimeUnit.SECONDS));
        }
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from outbox where event_type='ORDER_COMPLETED'", Integer.class));
    }

    private String receive(String id) {
        reception.receive(UUID.randomUUID(), new OrderCreatedEvent(id, Instant.now(),
                List.of(new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Mozzarella")))));
        return id;
    }

    private void failAfterOutboxWrite() {
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("Outbox unavailable");
        }).when(outboxTarget()).save(any());
    }

    private OutboxRepository outboxTarget() {
        return AopTestUtils.getUltimateTargetObject(outboxRepository);
    }
}
