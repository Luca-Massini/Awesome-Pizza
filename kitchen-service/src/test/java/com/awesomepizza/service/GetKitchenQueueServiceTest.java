package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.entity.KitchenOrder;
import com.awesomepizza.repository.KitchenQueueRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GetKitchenQueueServiceTest {
    @Test
    void mapsWaitingOrdersWithoutChangingTheirOrder() {
        var repository = mock(KitchenQueueRepository.class);
        var now = Instant.now();
        var order = new KitchenOrder(UUID.randomUUID().toString(), new ObjectMapper().createArrayNode(), now, now);
        when(repository.findWaitingOrders()).thenReturn(List.of(order));
        var result = new GetKitchenQueueService(repository).getOrders();
        assertEquals(order.getId(), result.get(0).orderId());
        assertEquals(OrderStatus.CONFIRMED, result.get(0).status());
        verify(repository).findWaitingOrders();
        verifyNoMoreInteractions(repository);
    }
}
