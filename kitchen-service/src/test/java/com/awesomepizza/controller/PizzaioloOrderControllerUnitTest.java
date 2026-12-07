package com.awesomepizza.controller;

import com.awesomepizza.command.ClaimNextOrderCommand;
import com.awesomepizza.command.CompleteOrderCommand;
import com.awesomepizza.command.GetPizzaioloOrdersCommand;
import com.awesomepizza.command.StreamPizzaioloOrdersCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandResult;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PizzaioloOrderControllerUnitTest {
    private final GetPizzaioloOrdersCommand queue = mock(GetPizzaioloOrdersCommand.class);
    private final ClaimNextOrderCommand claim = mock(ClaimNextOrderCommand.class);
    private final CompleteOrderCommand complete = mock(CompleteOrderCommand.class);
    private final StreamPizzaioloOrdersCommand stream = mock(StreamPizzaioloOrdersCommand.class);
    private final PizzaioloOrderController controller = new PizzaioloOrderController(queue, claim, complete, stream);

    @Test
    void mapsCommandFailuresWithoutConvertingThemToEmptyQueue() {
        var missing = new CommandError("NOT_IMPLEMENTED", "not implemented");
        var invalid = new CommandError("INVALID", "invalid");
        when(queue.execute(null)).thenReturn(CommandResult.failure(missing));
        when(claim.execute(null)).thenReturn(CommandResult.failure(invalid));
        when(complete.execute("id")).thenReturn(CommandResult.failure(invalid));

        assertEquals(HttpStatus.NOT_IMPLEMENTED, controller.getOrders().getStatusCode());
        var response = controller.claimNextOrder();
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertSame(invalid, response.getBody());
        assertEquals(HttpStatus.BAD_REQUEST, controller.completeOrder("id").getStatusCode());
    }

    @Test
    void emptyClaimIsNoContentAndSuccessfulStreamReturnsEmitter() {
        var emitter = new SseEmitter();
        when(claim.execute(null)).thenReturn(CommandResult.success(null));
        when(stream.execute(null)).thenReturn(CommandResult.success(emitter));

        assertEquals(HttpStatus.NO_CONTENT, controller.claimNextOrder().getStatusCode());
        assertSame(emitter, controller.streamOrders().getBody());
    }
}
