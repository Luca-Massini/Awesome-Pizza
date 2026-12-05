package com.awesomepizza.consumer;

import com.awesomepizza.event.OrderCreatedEvent;
import com.awesomepizza.service.OrderEventDecoder;
import com.awesomepizza.service.OrderReceptionService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

class OrderCreatedConsumerTest {
    @Test
    void validatesThenDelegatesWithoutAccessingPersistence() {
        var decoder = mock(OrderEventDecoder.class);
        var service = mock(OrderReceptionService.class);
        var eventId = UUID.randomUUID();
        var event = new OrderCreatedEvent(UUID.randomUUID().toString(), Instant.now(), List.of());
        when(decoder.decodeEventId(eventId.toString())).thenReturn(eventId);
        when(decoder.decode(event.orderId(), "ORDER_CREATED", "json")).thenReturn(event);
        new OrderCreatedConsumer(decoder, service)
                .receive(event.orderId(), eventId.toString(), "ORDER_CREATED", "json");
        var ordered = inOrder(decoder, service);
        ordered.verify(decoder).decodeEventId(eventId.toString());
        ordered.verify(decoder).decode(event.orderId(), "ORDER_CREATED", "json");
        ordered.verify(service).receive(eventId, event);
    }

    @Test
    void invalidMessageDoesNotReachService() {
        var decoder = mock(OrderEventDecoder.class);
        var service = mock(OrderReceptionService.class);
        when(decoder.decodeEventId(null)).thenThrow(new IllegalArgumentException("Missing eventId"));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderCreatedConsumer(decoder, service).receive("key", null, "ORDER_CREATED", "json"));
        verifyNoInteractions(service);
    }

    @Test
    void transactionFailureEscapesListenerForRetryInsteadOfAcknowledging() {
        var decoder = mock(OrderEventDecoder.class);
        var service = mock(OrderReceptionService.class);
        var id = UUID.randomUUID();
        var event = new OrderCreatedEvent(UUID.randomUUID().toString(), Instant.now(), List.of());
        when(decoder.decodeEventId("id")).thenReturn(id);
        when(decoder.decode("key", "ORDER_CREATED", "json")).thenReturn(event);
        var failure = new IllegalStateException("Commit failed");
        doThrow(failure).when(service).receive(id, event);
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> new OrderCreatedConsumer(decoder, service).receive("key", "id", "ORDER_CREATED", "json")));
    }
}
