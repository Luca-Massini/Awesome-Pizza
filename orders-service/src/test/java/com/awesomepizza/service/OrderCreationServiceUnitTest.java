package com.awesomepizza.service;

import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.OrderItemRequest;
import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.Pizzas;
import com.awesomepizza.repository.OrderCreationRepository;
import com.awesomepizza.repository.OrderIdempotencyRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrderCreationServiceUnitTest {
    private final OrderCreationRepository repository = mock(OrderCreationRepository.class);
    private final OrderIdempotencyRepository idempotency = mock(OrderIdempotencyRepository.class);
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final OrderCreationService service = new OrderCreationService(repository, idempotency, mapper);
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final UUID key = UUID.randomUUID();
    private final CreateOrderRequest request = new CreateOrderRequest(List.of(
            new OrderItemRequest("Marinara", 1), new OrderItemRequest("Margherita", 2),
            new OrderItemRequest("Marinara", 3)));

    @Test
    void expiredKeyAtExactBoundaryCreatesOrderAndPreservesItemSnapshots() {
        when(idempotency.lock(key)).thenReturn(new OrderIdempotencyRepository.Entry("old", "old-id", now));
        when(idempotency.currentTime()).thenReturn(now);
        var marinara = pizza("Marinara", List.of("Aglio"));
        var margherita = pizza("Margherita", List.of("Pomodoro", "Mozzarella"));
        when(repository.findPizzasForCreation(List.of("Margherita", "Marinara")))
                .thenReturn(List.of(marinara, margherita));

        var response = service.create(key, request);

        assertEquals(OrderStatus.PENDING_CONFIRMATION, response.status());
        var order = ArgumentCaptor.forClass(ActiveOrder.class);
        var event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(order.capture(), event.capture());
        assertEquals(response.orderId(), order.getValue().getId());
        assertEquals(List.of(1, 2, 3), order.getValue().getItems().stream().map(item -> item.getQuantity()).toList());
        var snapshots = event.getValue().getPayload().get("pizzas");
        assertEquals("Marinara", snapshots.get(0).get("name").asText());
        assertEquals("Mozzarella", snapshots.get(1).get("ingredients").get(1).asText());
        assertEquals(3, snapshots.get(2).get("quantity").asInt());
        verify(idempotency).save(key, mapper.valueToTree(request).toString(), response.orderId(),
                now.plus(Duration.ofHours(3)));
    }

    @Test
    void unexpiredIdenticalRequestReplaysWithoutCatalogOrWrites() {
        var payload = mapper.valueToTree(request).toString();
        when(idempotency.lock(key)).thenReturn(
                new OrderIdempotencyRepository.Entry(payload, "existing", now.plusNanos(1)));
        when(idempotency.currentTime()).thenReturn(now);

        var result = service.create(key, request);

        assertEquals("existing", result.orderId());
        assertEquals(OrderStatus.PENDING_CONFIRMATION, result.status());
        verifyNoInteractions(repository);
        verify(idempotency, never()).save(any(), any(), any(), any());
    }

    @Test
    void unexpiredDifferentRequestFailsWithoutCatalogOrWrites() {
        when(idempotency.lock(key)).thenReturn(
                new OrderIdempotencyRepository.Entry("other", "existing", now.plusSeconds(1)));
        when(idempotency.currentTime()).thenReturn(now);

        assertThrows(IdempotencyConflictException.class, () -> service.create(key, request));
        verifyNoInteractions(repository);
        verify(idempotency, never()).save(any(), any(), any(), any());
    }

    private Pizzas pizza(String name, List<String> ingredients) {
        var pizza = mock(Pizzas.class);
        when(pizza.getName()).thenReturn(name);
        when(pizza.isActive()).thenReturn(true);
        when(pizza.ingredientSnapshot()).thenReturn(ingredients);
        return pizza;
    }
}
