package com.awesomepizza.command;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.service.GetOrderStatusService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GetOrderStatusCommandTest {
    @Test
    void validatesOrderIdBeforeDelegating() {
        var service = mock(GetOrderStatusService.class);
        var command = new GetOrderStatusCommand(service);

        assertEquals("INVALID_ORDER_ID", command.execute(null).error().code());
        assertEquals("INVALID_ORDER_ID", command.execute(" ").error().code());
        verifyNoInteractions(service);

        var response = new OrderStatusResponse("id", OrderStatus.CONFIRMED);
        when(service.getStatus("id")).thenReturn(response);
        assertEquals(response, command.execute("id").data());
        verify(service).getStatus("id");
    }
}
