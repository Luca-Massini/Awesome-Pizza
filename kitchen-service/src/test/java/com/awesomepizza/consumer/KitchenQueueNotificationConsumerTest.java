package com.awesomepizza.consumer;

import com.awesomepizza.service.KitchenQueueRefreshService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class KitchenQueueNotificationConsumerTest {
    @Test
    void refreshesQueueForEntryAndClaimButNotCompletion() {
        var streams = mock(KitchenQueueRefreshService.class);
        var consumer = new KitchenQueueNotificationConsumer(streams);
        consumer.receive("order", "ORDER_CONFIRMED");
        consumer.receive("order", "ORDER_CLAIMED");
        consumer.receive("order", "ORDER_COMPLETED");
        verify(streams, times(2)).refresh();
    }

    @Test
    void rejectsMissingHeadersAndPropagatesRefreshFailures() {
        var streams = mock(KitchenQueueRefreshService.class);
        var consumer = new KitchenQueueNotificationConsumer(streams);
        assertThrows(IllegalArgumentException.class, () -> consumer.receive(null, "ORDER_CLAIMED"));
        assertThrows(IllegalArgumentException.class, () -> consumer.receive(" ", "ORDER_CLAIMED"));
        assertThrows(IllegalArgumentException.class, () -> consumer.receive("order", null));
        assertThrows(IllegalArgumentException.class, () -> consumer.receive("order", " "));
        verifyNoInteractions(streams);
        var failure = new IllegalStateException("database unavailable");
        doThrow(failure).when(streams).refresh();
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> consumer.receive("order", "ORDER_CONFIRMED")));
    }
}
