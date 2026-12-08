package com.awesomepizza.consumer;

import com.awesomepizza.service.KitchenQueueRefreshService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KitchenQueueNotificationConsumer {
    private final KitchenQueueRefreshService service;

    @KafkaListener(id = "kitchen-queue-notifications", topics = "${kitchen.kafka.outbox-topic}",
            groupId = "#{@kitchenQueueConsumerGroup}",
            containerFactory = "kitchenQueueListenerFactory",
            properties = "auto.offset.reset=latest",
            autoStartup = "${kitchen.kafka.queue-stream-consumer-enabled:true}")
    public void receive(@Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String orderId,
                        @Header(name = "eventType", required = false) String eventType) {
        if (orderId == null || orderId.isBlank() || eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("Invalid kitchen queue notification");
        }
        if ("ORDER_CONFIRMED".equals(eventType) || "ORDER_CLAIMED".equals(eventType)) {
            service.refresh();
        }
    }
}
