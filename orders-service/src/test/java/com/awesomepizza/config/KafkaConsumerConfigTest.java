package com.awesomepizza.config;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class KafkaConsumerConfigTest {
    private final KafkaConsumerConfig config = new KafkaConsumerConfig();
    @Autowired KafkaProperties properties;
    @Autowired KafkaListenerEndpointRegistry registry;

    @Test
    void listenerUsesGroupAndRecordAcknowledgement() {
        var factory = config.kitchenConsumerFactory(properties);
        assertEquals("awesome-pizza-orders", factory.getConfigurationProperties().get(ConsumerConfig.GROUP_ID_CONFIG));
        assertEquals(false, factory.getConfigurationProperties().get(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG));
        assertEquals("earliest", factory.getConfigurationProperties().get(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG));
        var container = registry.getListenerContainer("orders-kitchen-events");
        assertNotNull(container);
        assertFalse(container.isRunning());
        assertEquals("awesome-pizza-orders", container.getContainerProperties().getGroupId());
        assertEquals(ContainerProperties.AckMode.RECORD, container.getContainerProperties().getAckMode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void invalidMessageGoesToDltAndFailureDoesNotRecover() {
        KafkaTemplate<Object, Object> template = mock(KafkaTemplate.class);
        when(template.getProducerFactory()).thenReturn(mock(ProducerFactory.class));
        when(template.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka unavailable")));
        var recoverer = config.kitchenDeadLetterRecoverer(template, "awesome-pizza.kitchen-events.dlt");
        recoverer.setVerifyPartition(false);
        var handler = config.kitchenErrorHandler(recoverer);
        var record = new ConsumerRecord<String, String>("awesome-pizza.kitchen-events", 0, 1, "key", "json");
        Consumer<String, String> consumer = mock(Consumer.class);
        var container = mock(MessageListenerContainer.class);
        assertTrue(handler.handleOne(new IllegalArgumentException("Invalid"), record, consumer, container));
        var captor = org.mockito.ArgumentCaptor.forClass(ProducerRecord.class);
        verify(template).send(captor.capture());
        assertEquals("awesome-pizza.kitchen-events.dlt", captor.getValue().topic());
        assertEquals(0, captor.getValue().partition());
        assertEquals("key", captor.getValue().key());
        assertEquals("json", captor.getValue().value());
        assertFalse(handler.handleOne(new IllegalArgumentException("Invalid"), record, consumer, container));
        verify(consumer, never()).commitSync(anyMap());
    }

    @Test
    @SuppressWarnings("unchecked")
    void retriesTransientFailureTwiceBeforeRecovery() {
        var recoverer = mock(DeadLetterPublishingRecoverer.class);
        var handler = config.kitchenErrorHandler(recoverer);
        var record = new ConsumerRecord<String, String>("awesome-pizza.kitchen-events", 0, 2, "key", "json");
        Consumer<String, String> consumer = mock(Consumer.class);
        var container = mock(MessageListenerContainer.class);
        var failure = new IllegalStateException("Database unavailable");
        assertFalse(handler.handleOne(failure, record, consumer, container));
        assertFalse(handler.handleOne(failure, record, consumer, container));
        verifyNoInteractions(recoverer);
        assertTrue(handler.handleOne(failure, record, consumer, container));
        verify(recoverer).accept(record, consumer, failure);
    }
}
