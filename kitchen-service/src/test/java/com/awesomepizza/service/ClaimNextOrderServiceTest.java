package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.PizzaResponse;
import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.repository.KitchenQueueRepository;
import com.awesomepizza.repository.OutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClaimNextOrderServiceTest {
    @Test
    void locksBeforeClaimAndWritesTransitionWithClaimTimestamp() {
        var repository = mock(KitchenQueueRepository.class);
        var outbox = mock(OutboxRepository.class);
        var mapper = new ObjectMapper().findAndRegisterModules();
        var now = Instant.now();
        var order = new KitchenOrder(UUID.randomUUID().toString(), mapper.createArrayNode(), now, now);
        when(repository.findNextOrder()).thenReturn(order);
        var result = new ClaimNextOrderService(repository, outbox, mapper, new KitchenOrderPizzaMapper(mapper)).claimNext();
        assertEquals(OrderStatus.IN_PREPARATION, result.status());
        var calls = inOrder(repository, outbox);
        calls.verify(repository).lockQueue();
        calls.verify(repository).hasOrderInPreparation();
        calls.verify(repository).findNextOrder();
        var event = ArgumentCaptor.forClass(OutboxEvent.class);
        calls.verify(outbox).save(event.capture());
        assertEquals("ORDER_CLAIMED", event.getValue().getEventType());
        assertEquals(order.getClaimedAt(), event.getValue().getCreatedAt());
        assertEquals(order.getId(), event.getValue().getPayload().get("orderId").asText());
    }

    @Test
    void emptyQueueDoesNotPublishAnEvent() {
        var repository = mock(KitchenQueueRepository.class);
        var outbox = mock(OutboxRepository.class);
        var mapper = new ObjectMapper();
        var service = new ClaimNextOrderService(repository, outbox, mapper, new KitchenOrderPizzaMapper(mapper));

        assertNull(service.claimNext());
        var calls = inOrder(repository);
        calls.verify(repository).lockQueue();
        calls.verify(repository).hasOrderInPreparation();
        calls.verify(repository).findNextOrder();
        verifyNoInteractions(outbox);
    }

    @Test
    void orderAlreadyInPreparationPreventsClaimAndPublication() {
        var repository = mock(KitchenQueueRepository.class);
        var outbox = mock(OutboxRepository.class);
        var mapper = new ObjectMapper();
        var service = new ClaimNextOrderService(repository, outbox, mapper, new KitchenOrderPizzaMapper(mapper));
        when(repository.hasOrderInPreparation()).thenReturn(true);

        var error = assertThrows(KitchenOrderException.class, service::claimNext);
        assertEquals(KitchenOrderException.Reason.ORDER_ALREADY_IN_PREPARATION, error.reason());
        verify(repository).lockQueue();
        verify(repository, never()).findNextOrder();
        verifyNoInteractions(outbox);
    }

    @Test
    void responsePreservesEachPizzaAndIngredient() {
        var repository = mock(KitchenQueueRepository.class);
        var outbox = mock(OutboxRepository.class);
        var mapper = new ObjectMapper().findAndRegisterModules();
        var pizzas = List.of(new PizzaResponse("Margherita", 2, List.of("Pomodoro", "Mozzarella")),
                new PizzaResponse("Bianca", 1, List.of()));
        var now = Instant.now();
        var order = new KitchenOrder(UUID.randomUUID().toString(), mapper.valueToTree(pizzas), now, now);
        when(repository.findNextOrder()).thenReturn(order);

        var result = new ClaimNextOrderService(repository, outbox, mapper, new KitchenOrderPizzaMapper(mapper)).claimNext();

        assertEquals(order.getId(), result.orderId());
        assertEquals(OrderStatus.IN_PREPARATION, result.status());
        assertEquals(pizzas, result.pizzas());
        verify(outbox).save(any());
    }
}
