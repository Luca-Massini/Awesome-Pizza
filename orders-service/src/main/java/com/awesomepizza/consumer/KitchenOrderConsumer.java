package com.awesomepizza.consumer;

import com.awesomepizza.service.KitchenEventDecoder;
import com.awesomepizza.service.KitchenEventReceptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KitchenOrderConsumer {
    private final KitchenEventDecoder decoder;
    private final KitchenEventReceptionService receptionService;

    @KafkaListener(id = "orders-kitchen-events", topics = "${orders.kafka.kitchen-topic}",
            groupId = "${spring.kafka.consumer.group-id}", containerFactory = "kitchenKafkaListenerContainerFactory",
            autoStartup = "${orders.kafka.kitchen-consumer-enabled:true}")
    public void receive(@Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String key,
                        @Header(name = "eventId", required = false) String eventId,
                        @Header(name = "eventType", required = false) String eventType,
                        @Payload(required = false) String payload) {
        var event = decoder.decode(key, eventId, eventType, payload);
        receptionService.receive(event.eventId(), event.event());
    }
}
