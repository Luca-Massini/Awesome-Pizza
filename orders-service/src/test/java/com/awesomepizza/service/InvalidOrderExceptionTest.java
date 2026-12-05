package com.awesomepizza.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InvalidOrderExceptionTest {
    @Test
    void preservesMissingPizzaReasonAndMessage() {
        var exception = new InvalidOrderException(InvalidOrderException.Reason.PIZZA_NOT_FOUND, "Unknown");
        assertInstanceOf(RuntimeException.class, exception);
        assertEquals(InvalidOrderException.Reason.PIZZA_NOT_FOUND, exception.reason());
        assertEquals("Pizza does not exist: Unknown", exception.getMessage());
    }

    @Test
    void preservesInactivePizzaReasonAndMessage() {
        var exception = new InvalidOrderException(InvalidOrderException.Reason.PIZZA_NOT_ON_MENU, "Carbonara");
        assertEquals(InvalidOrderException.Reason.PIZZA_NOT_ON_MENU, exception.reason());
        assertEquals("Pizza is not on the menu: Carbonara", exception.getMessage());
    }
}
