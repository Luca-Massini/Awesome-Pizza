package com.awesomepizza.config;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.SendResult;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OutboxConfirmationConfigTest {
    private final OutboxConfirmationConfig config = new OutboxConfirmationConfig();
    private final String topic = "awesome-pizza.kitchen-outbox-confirmations.dlt";

    @Test
    @SuppressWarnings("unchecked")
    void retriesEveryFailureTwiceThenPublishesOriginalRecordToDlt() {
        KafkaTemplate<Object, Object> template = mock(KafkaTemplate.class);
        when(template.getProducerFactory()).thenReturn(mock(ProducerFactory.class));
        when(template.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        var recoverer = config.deadLetterRecoverer(template, topic);
        recoverer.setVerifyPartition(false);
        var handler = config.errorHandler(recoverer);
        var record = new ConsumerRecord<>("awesome-pizza.kitchen-events", 0, 7, "order-id", "payload");
        record.headers().add("eventId", "event-id".getBytes(StandardCharsets.UTF_8));
        Consumer<String, String> consumer = mock(Consumer.class);
        var container = mock(MessageListenerContainer.class);
        var failure = new IllegalArgumentException("Invalid header");

        assertFalse(handler.handleOne(failure, record, consumer, container));
        assertFalse(handler.handleOne(failure, record, consumer, container));
        verify(template, never()).send(any(ProducerRecord.class));
        assertTrue(handler.handleOne(failure, record, consumer, container));

        var captured = org.mockito.ArgumentCaptor.forClass(ProducerRecord.class);
        verify(template).send(captured.capture());
        var sent = captured.getValue();
        assertEquals(topic, sent.topic());
        assertEquals(0, sent.partition());
        assertEquals("order-id", sent.key());
        assertEquals("payload", sent.value());
        assertArrayEquals(record.headers().lastHeader("eventId").value(), sent.headers().lastHeader("eventId").value());
        assertNotNull(sent.headers().lastHeader(KafkaHeaders.DLT_EXCEPTION_MESSAGE));
    }

    @Test
    @SuppressWarnings("unchecked")
    void failedDltSendDoesNotRecoverOrCommitRecord() {
        KafkaTemplate<Object, Object> template = mock(KafkaTemplate.class);
        when(template.getProducerFactory()).thenReturn(mock(ProducerFactory.class));
        when(template.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka unavailable")));
        var recoverer = config.deadLetterRecoverer(template, topic);
        recoverer.setVerifyPartition(false);
        var handler = config.errorHandler(recoverer);
        var record = new ConsumerRecord<>("awesome-pizza.kitchen-events", 0, 8, "order-id", "payload");
        Consumer<String, String> consumer = mock(Consumer.class);
        var container = mock(MessageListenerContainer.class);
        var failure = new IllegalStateException("Database unavailable");

        assertFalse(handler.handleOne(failure, record, consumer, container));
        assertFalse(handler.handleOne(failure, record, consumer, container));
        assertFalse(handler.handleOne(failure, record, consumer, container));
        verify(template).send(any(ProducerRecord.class));
        verify(consumer, never()).commitSync(anyMap());
        verify(consumer, never()).commitAsync(anyMap(), any());
    }
}
