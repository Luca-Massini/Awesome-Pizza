package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.repository.OrderStatusRepository;
import com.awesomepizza.stream.OrderStatusStreams;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StreamOrderStatusServiceTest {
    private final OrderStatusRepository repository = mock(OrderStatusRepository.class);
    private final OrderStatusStreams streams = mock(OrderStatusStreams.class);
    private final StreamOrderStatusService service = new StreamOrderStatusService(repository, streams);

    @Test
    void subscribesWithPersistedOrderStatus() {
        var order = new ActiveOrder("order-1", Instant.EPOCH);
        order.applyKitchenStatus(OrderStatus.CONFIRMED, Instant.now());
        var emitter = new SseEmitter();
        when(repository.findById("order-1")).thenReturn(order);
        when(streams.subscribe(eq("order-1"), any())).thenAnswer(invocation -> {
            Supplier<OrderStatusResponse> initialStatus = invocation.getArgument(1);
            assertEquals(new OrderStatusResponse("order-1", OrderStatus.CONFIRMED), initialStatus.get());
            return emitter;
        });

        assertSame(emitter, service.stream("order-1"));
        verify(repository).findById("order-1");
    }

    @Test
    void missingOrderIsReportedDuringSubscription() {
        when(streams.subscribe(eq("missing"), any())).thenAnswer(invocation -> {
            Supplier<OrderStatusResponse> initialStatus = invocation.getArgument(1);
            return initialStatus.get();
        });

        var error = assertThrows(OrderNotFoundException.class, () -> service.stream("missing"));
        assertEquals("Order not found: missing", error.getMessage());
    }

    @Test
    void databaseFailureIsNotReportedAsMissingOrder() {
        var failure = new IllegalStateException("Database unavailable");
        when(repository.findById("order-1")).thenThrow(failure);
        when(streams.subscribe(eq("order-1"), any())).thenAnswer(invocation -> {
            Supplier<OrderStatusResponse> initialStatus = invocation.getArgument(1);
            return initialStatus.get();
        });

        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.stream("order-1")));
    }
}
