package com.awesomepizza.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderStatusStreamConfigTest {
    @Test
    void eachProcessGetsADistinctConsumerGroup() {
        var config = new OrderStatusStreamConfig();
        String first = config.orderStatusConsumerGroup();
        String second = config.orderStatusConsumerGroup();

        assertTrue(first.startsWith("awesome-pizza-order-status-"));
        assertNotEquals(first, second);
    }
}
