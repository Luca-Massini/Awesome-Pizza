package com.awesomepizza.controller;

import com.awesomepizza.service.InvalidOrderException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class OrderErrorHandlerTest {
    @Test
    void unavailablePizzaReturnsBadRequestWithExplicitError() {
        for (var reason : InvalidOrderException.Reason.values()) {
            var exception = new InvalidOrderException(reason, "Pizza");
            var response = new OrderErrorHandler().handleInvalidOrder(exception);
            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(reason.name(), response.getBody().code());
            assertEquals(exception.getMessage(), response.getBody().message());
        }
    }
}
