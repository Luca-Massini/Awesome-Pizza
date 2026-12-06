package com.awesomepizza.consumer;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.event.KitchenOrderEvent;
import com.awesomepizza.service.KitchenEventDecoder;
import com.awesomepizza.service.KitchenEventReceptionService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class KitchenOrderConsumerTest {
    @Test
    void decodesBeforeDelegatingAndPropagatesFailures() {
        var decoder = mock(KitchenEventDecoder.class);
        var reception = mock(KitchenEventReceptionService.class);
        var consumer = new KitchenOrderConsumer(decoder, reception);
        var id = UUID.randomUUID();
        var event = new KitchenOrderEvent(UUID.randomUUID().toString(), OrderStatus.CONFIRMED, Instant.now());
        when(decoder.decode("key", "id", "type", "payload"))
                .thenReturn(new KitchenEventDecoder.DecodedEvent(id, event));
        consumer.receive("key", "id", "type", "payload");
        verify(reception).receive(id, event);
        doThrow(new IllegalArgumentException("Invalid")).when(decoder).decode(null, "id", "type", "payload");
        assertThrows(IllegalArgumentException.class, () -> consumer.receive(null, "id", "type", "payload"));
        verifyNoMoreInteractions(reception);
        doThrow(new IllegalStateException("DB unavailable")).when(reception).receive(id, event);
        assertThrows(IllegalStateException.class, () -> consumer.receive("key", "id", "type", "payload"));
    }
}
