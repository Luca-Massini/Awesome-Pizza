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
import org.springframework.util.backoff.FixedBackOff;

import java.time.Duration;
import java.util.Map;

@Configuration
public class OutboxConfirmationConfig {
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> outboxConfirmationListenerFactory(
            ConsumerFactory<String, String> kitchenConsumerFactory,
            KafkaTemplate<Object, Object> template,
            @Value("${orders.kafka.outbox-confirmation-dead-letter-topic}") String deadLetterTopic) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(kitchenConsumerFactory);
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
        var errors = new DefaultErrorHandler(recoverer, new FixedBackOff(1000, 2));
        errors.setClassifications(Map.of(), true);
        return errors;
    }
}
