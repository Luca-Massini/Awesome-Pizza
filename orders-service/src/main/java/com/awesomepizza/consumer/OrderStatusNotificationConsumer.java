package com.awesomepizza.consumer;

import com.awesomepizza.service.OrderStatusRefreshService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderStatusNotificationConsumer {
    private final OrderStatusRefreshService service;

    @KafkaListener(id = "orders-status-notifications", topics = "${orders.kafka.status-topic}",
            groupId = "#{@orderStatusConsumerGroup}",
            containerFactory = "outboxConfirmationListenerFactory",
            properties = "auto.offset.reset=latest",
            autoStartup = "${orders.kafka.status-consumer-enabled:true}")
    public void receive(@Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String orderId,
                        @Header(name = "eventType", required = false) String eventType) {
        if (orderId == null || orderId.isBlank() || !"ORDER_STATUS_UPDATED".equals(eventType)) {
            throw new IllegalArgumentException("Invalid order status notification");
        }
        service.refresh(orderId);
    }
}
