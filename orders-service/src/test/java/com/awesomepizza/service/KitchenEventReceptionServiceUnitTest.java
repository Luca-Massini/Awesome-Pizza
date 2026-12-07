package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.entity.OutboxEvent;
import com.awesomepizza.entity.ProcessedKitchenEvent;
import com.awesomepizza.event.KitchenOrderEvent;
import com.awesomepizza.repository.KitchenEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KitchenEventReceptionServiceUnitTest {
    private final KitchenEventRepository repository = mock(KitchenEventRepository.class);
    private final KitchenEventReceptionService service =
            new KitchenEventReceptionService(repository, new ObjectMapper());
    private final Instant now = Instant.parse("2026-01-01T12:00:00Z");

    @Test
    void changedStatusCreatesNotificationForTheCorrectOrder() {
        var order = new ActiveOrder("order-1", now);
        var eventId = UUID.randomUUID();
        when(repository.lockOrder("order-1")).thenReturn(order);

        service.receive(eventId, new KitchenOrderEvent("order-1", OrderStatus.CONFIRMED, now));

        var outbox = ArgumentCaptor.forClass(OutboxEvent.class);
        var marker = ArgumentCaptor.forClass(ProcessedKitchenEvent.class);
        verify(repository).saveProcessedEvent(marker.capture());
        verify(repository).saveOutboxEvent(outbox.capture());
        assertEquals(eventId, marker.getValue().getId());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals("ORDER_STATUS_UPDATED", outbox.getValue().getEventType());
        assertEquals("order-1", outbox.getValue().getPayload().get("orderId").asText());
        assertEquals("CONFIRMED", outbox.getValue().getPayload().get("status").asText());
        assertSame(order, outbox.getValue().getOrder());
        assertNotNull(outbox.getValue().getId());
    }

    @Test
    void alreadyProcessedEventDoesNotCreateAnotherNotification() {
        var order = new ActiveOrder("order-1", now);
        var eventId = UUID.randomUUID();
        when(repository.lockOrder("order-1")).thenReturn(order);
        when(repository.findProcessedEvent(eventId)).thenReturn(new ProcessedKitchenEvent(eventId, order, now));

        service.receive(eventId, new KitchenOrderEvent("order-1", OrderStatus.CONFIRMED, now));

        assertEquals(OrderStatus.PENDING_CONFIRMATION, order.getStatus());
        verify(repository, never()).saveProcessedEvent(any());
        verify(repository, never()).saveOutboxEvent(any());
    }

    @Test
    void staleEventIsMarkedButDoesNotCreateANotification() {
        var order = new ActiveOrder("order-1", now);
        order.applyKitchenStatus(OrderStatus.CONFIRMED, now);
        when(repository.lockOrder("order-1")).thenReturn(order);

        service.receive(UUID.randomUUID(), new KitchenOrderEvent("order-1", OrderStatus.CONFIRMED, now));

        verify(repository).saveProcessedEvent(any());
        verify(repository, never()).saveOutboxEvent(any());
    }

    @Test
    void skippedTransitionDoesNotCreateAMarkerOrNotification() {
        var order = new ActiveOrder("order-1", now);
        when(repository.lockOrder("order-1")).thenReturn(order);

        assertThrows(IllegalArgumentException.class,
                () -> service.receive(UUID.randomUUID(),
                        new KitchenOrderEvent("order-1", OrderStatus.COMPLETED, now)));
        assertEquals(OrderStatus.PENDING_CONFIRMATION, order.getStatus());
        verify(repository, never()).saveProcessedEvent(any());
        verify(repository, never()).saveOutboxEvent(any());
    }
}
