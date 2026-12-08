package com.awesomepizza.service;

import com.awesomepizza.dto.KitchenQueueOrderResponse;
import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.stream.KitchenQueueStreams;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KitchenQueueRefreshServiceTest {
    private final GetKitchenQueueService queue = mock(GetKitchenQueueService.class);
    private final KitchenQueueStreams streams = new KitchenQueueStreams();
    private final KitchenQueueRefreshService service = new KitchenQueueRefreshService(queue, streams);

    @Test
    void refreshesSubscribersOnlyWhenQueueChanges() throws Exception {
        when(queue.getOrders()).thenReturn(List.of(), List.of(new KitchenQueueOrderResponse(
                "id", OrderStatus.CONFIRMED, List.of())), List.of(new KitchenQueueOrderResponse(
                "id", OrderStatus.CONFIRMED, List.of())));
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var emitter = streams.subscribe(queue::getOrders);
            service.refresh();
            service.refresh();
            verify(emitter, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void skipsDatabaseReadWithoutSubscribers() {
        service.refresh();
        verifyNoInteractions(queue);
    }

    @Test
    void propagatesReadFailureAndCanRecoverOnNextRefresh() throws Exception {
        var failure = new IllegalStateException("database unavailable");
        when(queue.getOrders()).thenReturn(List.of()).thenThrow(failure)
                .thenReturn(List.of(new KitchenQueueOrderResponse("id", OrderStatus.CONFIRMED, List.of())));
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var emitter = streams.subscribe(queue::getOrders);
            assertSame(failure, assertThrows(IllegalStateException.class, service::refresh));
            verify(emitter, times(1)).send(any(SseEmitter.SseEventBuilder.class));
            service.refresh();
            verify(emitter, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }
}
