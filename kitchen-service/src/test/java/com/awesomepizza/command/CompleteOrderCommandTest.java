package com.awesomepizza.command;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.PizzaioloOrderResponse;
import com.awesomepizza.service.CompleteOrderService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CompleteOrderCommandTest {
    @Test
    void validatesOrderIdBeforeDelegatingCompletion() {
        var service = mock(CompleteOrderService.class);
        var command = new CompleteOrderCommand(service);
        assertEquals("INVALID_ORDER_ID", command.execute(null).error().code());
        assertFalse(command.execute(" ").isSuccess());
        verifyNoInteractions(service);
        var order = new PizzaioloOrderResponse("id", OrderStatus.COMPLETED);
        when(service.complete("id")).thenReturn(order);
        assertEquals(order, command.execute("id").data());
        verify(service).complete("id");
    }
}
