package com.awesomepizza.controller;

import com.awesomepizza.command.CreateOrderCommand;
import com.awesomepizza.command.GetOrderStatusCommand;
import com.awesomepizza.command.StreamOrderStatusCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandResult;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderControllerUnitTest {
    @Test
    void notImplementedStatusCommandReturnsCorrectError() {
        var create = mock(CreateOrderCommand.class);
        var status = mock(GetOrderStatusCommand.class);
        var stream = mock(StreamOrderStatusCommand.class);
        var error = new CommandError("NOT_IMPLEMENTED", "not implemented");
        when(status.execute("id")).thenReturn(CommandResult.failure(error));

        var response = new OrderController(create, status, stream).getOrderStatus("id");

        assertEquals(HttpStatus.NOT_IMPLEMENTED, response.getStatusCode());
        assertSame(error, response.getBody());
        verifyNoInteractions(create, stream);
    }
}
