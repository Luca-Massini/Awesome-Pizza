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
}
