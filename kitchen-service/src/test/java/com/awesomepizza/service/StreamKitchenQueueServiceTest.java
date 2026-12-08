package com.awesomepizza.service;

import com.awesomepizza.stream.KitchenQueueStreams;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class StreamKitchenQueueServiceTest {
    private final GetKitchenQueueService queue = mock(GetKitchenQueueService.class);
    private final KitchenQueueStreams streams = new KitchenQueueStreams();
    private final StreamKitchenQueueService service = new StreamKitchenQueueService(queue, streams);

    @Test
    void subscribesWithCurrentQueue() throws Exception {
        when(queue.getOrders()).thenReturn(List.of());
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var result = service.stream();
            assertSame(emitters.constructed().getFirst(), result);
            verify(queue).getOrders();
            verify(result).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void queueFailureIsPropagatedBeforeCreatingEmitter() {
        var failure = new IllegalStateException("database unavailable");
        when(queue.getOrders()).thenThrow(failure);
        try (var emitters = mockConstruction(SseEmitter.class)) {
            assertSame(failure, assertThrows(IllegalStateException.class, service::stream));
            assertTrue(emitters.constructed().isEmpty());
        }
    }
}
