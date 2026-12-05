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
class KafkaConsumerConfigTest {
    private final KafkaConsumerConfig config = new KafkaConsumerConfig();
    @Autowired KafkaProperties properties;
    @Autowired KafkaListenerEndpointRegistry registry;

    @Test
    void usesConfiguredGroupAndCommitsOnlyAfterEachRecord() {
        var consumers = config.ordersConsumerFactory(properties);
        assertEquals("awesome-pizza-kitchen", consumers.getConfigurationProperties().get(ConsumerConfig.GROUP_ID_CONFIG));
        assertEquals(false, consumers.getConfigurationProperties().get(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG));
        assertEquals("earliest", consumers.getConfigurationProperties().get(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG));
        var container = registry.getListenerContainer("kitchen-orders");
        assertNotNull(container);
        assertFalse(container.isRunning());
        assertEquals("awesome-pizza-kitchen", container.getContainerProperties().getGroupId());
        assertEquals(ContainerProperties.AckMode.RECORD, container.getContainerProperties().getAckMode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void failedDltPublicationIsNotRecovered() {
        KafkaTemplate<Object, Object> template = mock(KafkaTemplate.class);
        when(template.getProducerFactory()).thenReturn(mock(org.springframework.kafka.core.ProducerFactory.class));
        when(template.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka unavailable")));
        var recoverer = config.ordersDeadLetterRecoverer(template, "awesome-pizza.orders.dlt");
        recoverer.setVerifyPartition(false);
        var handler = config.ordersErrorHandler(recoverer);
        var record = new ConsumerRecord<String, String>("awesome-pizza.orders", 0, 1, "key", "json");
        Consumer<String, String> consumer = mock(Consumer.class);
        var container = mock(MessageListenerContainer.class);
        assertFalse(handler.handleOne(new IllegalArgumentException("Invalid event"), record, consumer, container));
        verify(consumer, never()).commitSync(anyMap());
    }

    @Test
    @SuppressWarnings("unchecked")
    void malformedRecordIsRecoveredOnlyAfterSuccessfulDltSend() {
        KafkaTemplate<Object, Object> template = mock(KafkaTemplate.class);
        when(template.getProducerFactory()).thenReturn(mock(org.springframework.kafka.core.ProducerFactory.class));
        when(template.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        var recoverer = config.ordersDeadLetterRecoverer(template, "awesome-pizza.orders.dlt");
        recoverer.setVerifyPartition(false);
        var record = new ConsumerRecord<String, String>("awesome-pizza.orders", 0, 1, "key", "json");
        var handler = config.ordersErrorHandler(recoverer);
        assertTrue(handler.handleOne(new IllegalArgumentException("Invalid event"), record,
                mock(Consumer.class), mock(MessageListenerContainer.class)));
        var captor = org.mockito.ArgumentCaptor.forClass(ProducerRecord.class);
        verify(template).send(captor.capture());
        assertEquals("awesome-pizza.orders.dlt", captor.getValue().topic());
        assertEquals(0, captor.getValue().partition());
        assertEquals("key", captor.getValue().key());
        assertEquals("json", captor.getValue().value());
    }

    @Test
    @SuppressWarnings("unchecked")
    void transientFailureRetriesTwiceBeforeRecovery() {
        var recoverer = mock(org.springframework.kafka.listener.DeadLetterPublishingRecoverer.class);
        var handler = config.ordersErrorHandler(recoverer);
        var record = new ConsumerRecord<String, String>("awesome-pizza.orders", 0, 2, "key", "json");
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
