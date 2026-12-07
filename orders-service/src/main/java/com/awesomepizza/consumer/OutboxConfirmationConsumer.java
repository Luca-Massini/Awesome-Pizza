package com.awesomepizza.consumer;

import com.awesomepizza.service.OutboxConfirmationService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OutboxConfirmationConsumer {
    private final OutboxConfirmationService service;

    @KafkaListener(id = "orders-outbox-confirmations",
            topics = {"${orders.kafka.outbox-topic}", "${orders.kafka.status-topic}"},
            groupId = "${orders.kafka.outbox-confirmation-group}",
            containerFactory = "outboxConfirmationListenerFactory",
            autoStartup = "${orders.kafka.outbox-confirmation-enabled:true}")
    public void receive(@Header(name = "eventId", required = false) String eventId,
                        @Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String orderId,
                        @Header(name = "eventType", required = false) String eventType) {
        service.confirm(eventId, orderId, eventType);
    }
}
