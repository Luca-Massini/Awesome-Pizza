package com.awesomepizza.controller;

import com.awesomepizza.service.KitchenOrderException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class KitchenErrorHandlerTest {
    @Test
    void mapsMissingOrderTo404AndStateConflictsTo409() {
        var handler = new KitchenErrorHandler();
        for (var reason : KitchenOrderException.Reason.values()) {
            var response = handler.handleOrderError(new KitchenOrderException(reason, "Order error"));
            assertEquals(reason == KitchenOrderException.Reason.ORDER_NOT_FOUND
                    ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT, response.getStatusCode());
            assertEquals(reason.name(), response.getBody().code());
            assertEquals("Order error", response.getBody().message());
        }
    }
}
