package com.awesomepizza.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.UUID;

@Configuration
@EnableScheduling
public class OrderStatusStreamConfig {
    @Bean
    public String orderStatusConsumerGroup() {
        return "awesome-pizza-order-status-" + UUID.randomUUID();
    }
}
