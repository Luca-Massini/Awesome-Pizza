package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.repository.OrderStatusRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GetOrderStatusServiceTest {
    private final OrderStatusRepository repository = mock(OrderStatusRepository.class);
    private final GetOrderStatusService service = new GetOrderStatusService(repository);

    @Test
    void returnsOrderIdAndCurrentStatus() {
        var order = new ActiveOrder("id", Instant.now());
        order.applyKitchenStatus(OrderStatus.CONFIRMED, Instant.now());
        when(repository.findById("id")).thenReturn(order);

        assertEquals(new OrderStatusResponse("id", OrderStatus.CONFIRMED), service.getStatus("id"));
    }

    @Test
    void reportsMissingOrder() {
        var exception = assertThrows(OrderNotFoundException.class, () -> service.getStatus("missing"));
        assertEquals("Order not found: missing", exception.getMessage());
    }

    @Test
    void propagatesRepositoryFailureInsteadOfReportingMissingOrder() {
        var failure = new IllegalStateException("Database unavailable");
        when(repository.findById("id")).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.getStatus("id")));
    }
}
