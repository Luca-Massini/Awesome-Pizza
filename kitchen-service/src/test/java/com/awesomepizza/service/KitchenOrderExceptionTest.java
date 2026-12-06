package com.awesomepizza.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KitchenOrderExceptionTest {
    @Test
    void preservesReasonAndMessage() {
        var exception = new KitchenOrderException(KitchenOrderException.Reason.ORDER_NOT_FOUND, "Missing order");
        assertEquals(KitchenOrderException.Reason.ORDER_NOT_FOUND, exception.reason());
        assertEquals("Missing order", exception.getMessage());
    }
}
