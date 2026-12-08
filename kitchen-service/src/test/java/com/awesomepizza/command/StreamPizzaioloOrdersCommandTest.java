package com.awesomepizza.command;

import com.awesomepizza.service.StreamKitchenQueueService;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StreamPizzaioloOrdersCommandTest {
    @Test
    void delegatesAndReturnsEmitter() {
        var service = mock(StreamKitchenQueueService.class);
        var emitter = new SseEmitter();
        when(service.stream()).thenReturn(emitter);
        var result = new StreamPizzaioloOrdersCommand(service).execute(null);
        assertTrue(result.isSuccess());
        assertSame(emitter, result.data());
        verify(service).stream();
    }

    @Test
    void propagatesServiceFailures() {
        var service = mock(StreamKitchenQueueService.class);
        var failure = new IllegalStateException("database unavailable");
        when(service.stream()).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> new StreamPizzaioloOrdersCommand(service).execute(null)));
    }
}
