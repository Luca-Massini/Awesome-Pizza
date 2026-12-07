package com.awesomepizza.consumer;

import com.awesomepizza.service.OrderStatusRefreshService;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.annotation.KafkaListener;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderStatusNotificationConsumerTest {
    private final OrderStatusRefreshService service = mock(OrderStatusRefreshService.class);
    private final OrderStatusNotificationConsumer consumer = new OrderStatusNotificationConsumer(service);

    @Test
    void refreshesTheOrderNamedByTheNotification() {
        consumer.receive("order-1", "ORDER_STATUS_UPDATED");
        verify(service).refresh("order-1");
    }

    @Test
    void rejectsMissingKeyAndUnexpectedType() {
        assertThrows(IllegalArgumentException.class, () -> consumer.receive(null, "ORDER_STATUS_UPDATED"));
        assertThrows(IllegalArgumentException.class, () -> consumer.receive(" ", "ORDER_STATUS_UPDATED"));
        assertThrows(IllegalArgumentException.class, () -> consumer.receive("order-1", null));
        assertThrows(IllegalArgumentException.class, () -> consumer.receive("order-1", "ORDER_CREATED"));
        verifyNoInteractions(service);
    }

    @Test
    void propagatesRefreshFailureForKafkaRetry() {
        doThrow(new IllegalStateException("database unavailable")).when(service).refresh("order-1");
        assertThrows(IllegalStateException.class, () -> consumer.receive("order-1", "ORDER_STATUS_UPDATED"));
    }

    @Test
    void listensToStatusTopicWithPerProcessGroupAndLatestOffset() throws Exception {
        var method = OrderStatusNotificationConsumer.class.getMethod("receive", String.class, String.class);
        var listener = method.getAnnotation(KafkaListener.class);

        assertNotNull(listener);
        assertArrayEquals(new String[]{"${orders.kafka.status-topic}"}, listener.topics());
        assertEquals("#{@orderStatusConsumerGroup}", listener.groupId());
        assertTrue(Arrays.asList(listener.properties()).contains("auto.offset.reset=latest"));
        assertEquals("outboxConfirmationListenerFactory", listener.containerFactory());
    }
}
