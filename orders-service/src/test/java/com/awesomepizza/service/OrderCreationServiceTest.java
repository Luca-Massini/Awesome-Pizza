package com.awesomepizza.service;

import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.OrderItemRequest;
import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.Pizzas;
import com.awesomepizza.event.OrderCreatedEvent;
import com.awesomepizza.repository.OrderCreationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
@Sql("/order-test-data.sql")
class OrderCreationServiceTest {
    @Autowired OrderCreationService service;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean OrderCreationRepository repository;
    @MockitoSpyBean ObjectMapper objectMapper;

    @BeforeEach
    void mockPostgresLocksButUseRealH2CatalogAndWrites() {
        doAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            return entityManager.createQuery("select p from Pizzas p where p.name in :names", Pizzas.class)
                    .setParameter("names", invocation.getArgument(0)).getResultList();
        }).when(repository).findPizzasForCreation(anyCollection());
    }

    @Test
    void commitsOrderItemsAndExactlyOneUnpublishedSnapshotEvent() throws Exception {
        var response = service.create(request("Margherita", 2));
        UUID.fromString(response.orderId());
        assertEquals(OrderStatus.PENDING_CONFIRMATION, response.status());
        assertEquals(1, count("active_orders"));
        assertEquals(1, count("active_order_items"));
        assertEquals(1, count("outbox"));
        assertEquals(response.orderId(), jdbc.queryForObject("select order_id from outbox", String.class));
        assertEquals("ORDER_CREATED", jdbc.queryForObject("select event_type from outbox", String.class));
        assertNull(jdbc.queryForObject("select published_at from outbox", Object.class));
        assertEquals(2, jdbc.queryForObject("select quantity from active_order_items", Integer.class));
        var event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(any(ActiveOrder.class), event.capture());
        var payload = event.getValue().getPayload();
        assertEquals(response.orderId(), payload.get("orderId").asText());
        assertEquals(2, payload.at("/pizzas/0/quantity").asInt());
        assertEquals("Mozzarella", payload.at("/pizzas/0/ingredients/1").asText());
        assertEquals(objectMapper.valueToTree(event.getValue().getCreatedAt()), payload.get("createdAt"));
        assertEquals(event.getValue().getCreatedAt(), event.getValue().getOrder().getCreatedAt());
        var storedJson = jdbc.queryForObject("select payload from outbox", String.class);
        assertEquals(payload, objectMapper.readTree(storedJson));
    }

    @Test
    void unknownOrInactivePizzaRejectsEntireMixedOrder() {
        for (String unavailable : List.of("Unknown", "Carbonara")) {
            var request = new CreateOrderRequest(List.of(
                    new OrderItemRequest("Margherita", 2), new OrderItemRequest(unavailable, 1)));
            assertThrows(InvalidOrderException.class, () -> service.create(request));
        }
        assertNoWrites();
        verify(repository, never()).save(any(), any());
    }

    @Test
    void preservesMultipleLinesIncludingRepeatedPizza() {
        var response = service.create(new CreateOrderRequest(List.of(
                new OrderItemRequest("Margherita", 2), new OrderItemRequest("Marinara", 1),
                new OrderItemRequest("Margherita", 3))));
        assertNotNull(response.orderId());
        assertEquals(3, count("active_order_items"));
        assertEquals(1, count("outbox"));
        var event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(any(), event.capture());
        assertEquals(3, event.getValue().getPayload().get("pizzas").size());
        assertEquals(3, event.getValue().getPayload().at("/pizzas/2/quantity").asInt());
    }

    @Test
    void independentRequestsHaveDistinctOrderAndEventIds() {
        var first = service.create(request("Margherita", 1));
        var second = service.create(request("Margherita", 1));
        assertNotEquals(first.orderId(), second.orderId());
        assertEquals(2, count("active_orders"));
        assertEquals(2, jdbc.queryForObject("select count(distinct id) from outbox", Integer.class));
    }

    @Test
    void failedOutboxWriteRollsBackAlreadyInsertedOrderAndItems() {
        doAnswer(invocation -> {
            ActiveOrder order = invocation.getArgument(0);
            OutboxEvent event = invocation.getArgument(1);
            // A real H2 constraint failure occurs after order and item inserts.
            new OrderCreationRepository(entityManager).save(order, new OutboxEvent(event.getId(), order, null,
                    event.getPayload(), event.getCreatedAt()));
            return null;
        }).when(repository).save(any(), any());
        assertThrows(RuntimeException.class, () -> service.create(request("Margherita", 1)));
        assertNoWrites();
    }

    @Test
    void commitPhaseFailureDoesNotReturnAcceptedOrder() {
        doAnswer(invocation -> {
            invocation.callRealMethod();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void beforeCommit(boolean readOnly) {
                    throw new IllegalStateException("Commit failed");
                }
            });
            return null;
        }).when(repository).save(any(), any());
        assertThrows(IllegalStateException.class, () -> service.create(request("Margherita", 1)));
        assertNoWrites();
    }

    @Test
    void serializationFailureDoesNotWriteAnything() {
        doThrow(new IllegalArgumentException("Cannot serialize event"))
                .when(objectMapper).valueToTree(any(OrderCreatedEvent.class));
        assertThrows(IllegalArgumentException.class, () -> service.create(request("Margherita", 1)));
        assertNoWrites();
    }

    private CreateOrderRequest request(String pizza, int quantity) {
        return new CreateOrderRequest(List.of(new OrderItemRequest(pizza, quantity)));
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private void assertNoWrites() {
        assertEquals(0, count("active_orders"));
        assertEquals(0, count("active_order_items"));
        assertEquals(0, count("outbox"));
    }
}
