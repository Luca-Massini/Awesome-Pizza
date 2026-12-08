package com.awesomepizza.config;

import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Configuration
@EnableScheduling
public class KitchenQueueStreamConfig {
    @Bean
    public String kitchenQueueConsumerGroup() {
        return "awesome-pizza-kitchen-queue-" + UUID.randomUUID();
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> kitchenQueueListenerFactory(
            ConsumerFactory<String, String> ordersConsumerFactory,
            KafkaTemplate<Object, Object> template,
            @Value("${kitchen.kafka.queue-stream-dead-letter-topic}") String deadLetterTopic) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(ordersConsumerFactory);
        factory.setCommonErrorHandler(errorHandler(deadLetterRecoverer(template, deadLetterTopic)));
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return factory;
    }

    DeadLetterPublishingRecoverer deadLetterRecoverer(KafkaTemplate<Object, Object> template, String topic) {
        var recoverer = new DeadLetterPublishingRecoverer(template,
                (record, exception) -> new TopicPartition(topic, record.partition()));
        recoverer.setFailIfSendResultIsError(true);
        recoverer.setWaitForSendResultTimeout(Duration.ofSeconds(30));
        return recoverer;
    }

    DefaultErrorHandler errorHandler(DeadLetterPublishingRecoverer recoverer) {
        var handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000, 2));
        handler.setClassifications(Map.of(), true);
        return handler;
    }
}
