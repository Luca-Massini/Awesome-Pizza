package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.repository.KitchenQueueRepository;
import com.awesomepizza.repository.OutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CompleteOrderServiceTest {
    @Test
    void completesOnceAndDoesNotRepeatTransition() {
        var repository = mock(KitchenQueueRepository.class);
        var outbox = mock(OutboxRepository.class);
        var mapper = new ObjectMapper().findAndRegisterModules();
        var now = Instant.now();
        var order = new KitchenOrder(UUID.randomUUID().toString(), new ObjectMapper().createArrayNode(), now, now);
        order.claim(now);
        when(repository.findOrder(order.getId())).thenReturn(order);
        var service = new CompleteOrderService(repository, outbox, mapper);
        assertEquals(OrderStatus.COMPLETED, service.complete(order.getId()).status());
        assertEquals(OrderStatus.COMPLETED, service.complete(order.getId()).status());
        var event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(event.capture());
        assertEquals("ORDER_COMPLETED", event.getValue().getEventType());
        assertEquals(order.getCompletedAt(), event.getValue().getCreatedAt());
        assertEquals(order.getId(), event.getValue().getPayload().get("orderId").asText());
        verifyNoMoreInteractions(outbox);
    }

    @Test
    void rejectsMissingOrderWithoutPublishing() {
        var repository = mock(KitchenQueueRepository.class);
        var outbox = mock(OutboxRepository.class);
        var service = new CompleteOrderService(repository, outbox, new ObjectMapper());

        var error = assertThrows(KitchenOrderException.class, () -> service.complete("missing"));
        assertEquals(KitchenOrderException.Reason.ORDER_NOT_FOUND, error.reason());
        verify(repository).lockQueue();
        verifyNoInteractions(outbox);
    }

    @Test
    void rejectsUnclaimedOrderWithoutChangingItOrPublishing() {
        var repository = mock(KitchenQueueRepository.class);
        var outbox = mock(OutboxRepository.class);
        var now = Instant.now();
        var order = new KitchenOrder("order", new ObjectMapper().createArrayNode(), now, now);
        when(repository.findOrder("order")).thenReturn(order);
        var service = new CompleteOrderService(repository, outbox, new ObjectMapper());

        var error = assertThrows(KitchenOrderException.class, () -> service.complete("order"));
        assertEquals(KitchenOrderException.Reason.ORDER_NOT_IN_PREPARATION, error.reason());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertNull(order.getCompletedAt());
        verifyNoInteractions(outbox);
    }
}
