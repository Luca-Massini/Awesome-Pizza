package com.awesomepizza.config;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class KitchenQueueStreamConfigTest {
    private final KitchenQueueStreamConfig config = new KitchenQueueStreamConfig();
    @Autowired KafkaListenerEndpointRegistry registry;
    @Autowired String kitchenQueueConsumerGroup;

    @Test
    void eachPodGetsUniqueGroupAndListenerUsesRecordAcknowledgement() {
        assertNotEquals(config.kitchenQueueConsumerGroup(), config.kitchenQueueConsumerGroup());
        var listener = registry.getListenerContainer("kitchen-queue-notifications");
        assertNotNull(listener);
        assertFalse(listener.isRunning());
        assertEquals(kitchenQueueConsumerGroup, listener.getContainerProperties().getGroupId());
        assertEquals(ContainerProperties.AckMode.RECORD, listener.getContainerProperties().getAckMode());
        assertEquals("latest", listener.getContainerProperties().getKafkaConsumerProperties().getProperty("auto.offset.reset"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsToDedicatedDltOnlyAfterThreeFailures() {
        KafkaTemplate<Object, Object> template = mock(KafkaTemplate.class);
        when(template.getProducerFactory()).thenReturn(mock(ProducerFactory.class));
        when(template.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        var recoverer = config.deadLetterRecoverer(template, "awesome-pizza.kitchen-queue-stream.dlt");
        recoverer.setVerifyPartition(false);
        var handler = config.errorHandler(recoverer);
        var record = new ConsumerRecord<>("awesome-pizza.kitchen-events", 0, 7, "key", "payload");
        Consumer<String, String> consumer = mock(Consumer.class);
        var container = mock(MessageListenerContainer.class);
        var error = new IllegalArgumentException("Invalid notification");
        assertFalse(handler.handleOne(error, record, consumer, container));
        assertFalse(handler.handleOne(error, record, consumer, container));
        verify(template, never()).send(any(ProducerRecord.class));
        assertTrue(handler.handleOne(error, record, consumer, container));
        var captured = org.mockito.ArgumentCaptor.forClass(ProducerRecord.class);
        verify(template).send(captured.capture());
        assertEquals("awesome-pizza.kitchen-queue-stream.dlt", captured.getValue().topic());
        assertEquals(0, captured.getValue().partition());
        assertEquals("key", captured.getValue().key());
        assertEquals("payload", captured.getValue().value());
    }

    @Test
    @SuppressWarnings("unchecked")
    void unsuccessfulDltPublicationDoesNotRecoverRecord() {
        KafkaTemplate<Object, Object> template = mock(KafkaTemplate.class);
        when(template.getProducerFactory()).thenReturn(mock(ProducerFactory.class));
        when(template.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka unavailable")));
        var recoverer = config.deadLetterRecoverer(template, "awesome-pizza.kitchen-queue-stream.dlt");
        recoverer.setVerifyPartition(false);
        var handler = config.errorHandler(recoverer);
        var record = new ConsumerRecord<>("awesome-pizza.kitchen-events", 0, 1, "key", "payload");
        Consumer<String, String> consumer = mock(Consumer.class);
        var container = mock(MessageListenerContainer.class);
        var error = new IllegalStateException("database unavailable");
        assertFalse(handler.handleOne(error, record, consumer, container));
        assertFalse(handler.handleOne(error, record, consumer, container));
        assertFalse(handler.handleOne(error, record, consumer, container));
        verify(consumer, never()).commitSync(anyMap());
        verify(consumer, never()).commitAsync(anyMap(), any());
    }
}
