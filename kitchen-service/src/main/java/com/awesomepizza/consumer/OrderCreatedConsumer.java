package com.awesomepizza.consumer;

import com.awesomepizza.event.OrderCreatedEvent;
import com.awesomepizza.service.OrderEventDecoder;
import com.awesomepizza.service.OrderReceptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OrderCreatedConsumer {
    private final OrderEventDecoder decoder;
    private final OrderReceptionService receptionService;

    @KafkaListener(id = "kitchen-orders", topics = "${kitchen.kafka.orders-topic}",
            groupId = "${spring.kafka.consumer.group-id}", containerFactory = "ordersKafkaListenerContainerFactory",
            autoStartup = "${kitchen.kafka.orders-consumer-enabled:true}")
    public void receive(
            @Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String key,
            @Header(name = "eventId", required = false) String eventId,
            @Header(name = "eventType", required = false) String eventType,
            @Payload(required = false) String payload) {
        UUID id = decoder.decodeEventId(eventId);
        OrderCreatedEvent event = decoder.decode(key, eventType, payload);
        receptionService.receive(id, event);
    }
}
