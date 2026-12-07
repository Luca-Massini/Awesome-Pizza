package com.awesomepizza.command;

import com.awesomepizza.service.StreamOrderStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StreamOrderStatusCommandTest {
    @Test
    void validatesOrderIdAndDelegates() {
        var service = mock(StreamOrderStatusService.class);
        var command = new StreamOrderStatusCommand(service);
        assertEquals("INVALID_ORDER_ID", command.execute(null).error().code());
        assertEquals("INVALID_ORDER_ID", command.execute(" ").error().code());
        verifyNoInteractions(service);
        var emitter = new SseEmitter();
        when(service.stream("id")).thenReturn(emitter);
        assertSame(emitter, command.execute("id").data());
        verify(service).stream("id");
    }
}
