package com.awesomepizza.command;

import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.OrderAcceptedResponse;
import com.awesomepizza.dto.OrderItemRequest;
import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.service.OrderCreationService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CreateOrderCommandTest {
    private ValidatorFactory factory;
    private OrderCreationService service;
    private CreateOrderCommand command;

    @BeforeEach
    void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        service = mock(OrderCreationService.class);
        command = new CreateOrderCommand(factory.getValidator(), service);
    }

    @AfterEach
    void closeValidator() {
        factory.close();
    }

    @Test
    void validRequestDelegatesToService() {
        var request = new CreateOrderRequest(List.of(new OrderItemRequest("Margherita", 2)));
        var response = new OrderAcceptedResponse("order-1", OrderStatus.PENDING_CONFIRMATION);
        when(service.create(request)).thenReturn(response);

        assertTrue(command.canExecute(request));
        verifyNoInteractions(service);
        assertSame(response, command.execute(request).data());
        verify(service).create(request);
    }

    @Test
    void invalidRequestsNeverReachService() {
        var requests = Arrays.asList(null, new CreateOrderRequest(null),
                new CreateOrderRequest(List.of()), new CreateOrderRequest(Arrays.asList((OrderItemRequest) null)),
                new CreateOrderRequest(List.of(new OrderItemRequest(" ", 1))),
                new CreateOrderRequest(List.of(new OrderItemRequest(null, 1))),
                new CreateOrderRequest(List.of(new OrderItemRequest("Margherita", null))),
                new CreateOrderRequest(List.of(new OrderItemRequest("Margherita", 0))),
                new CreateOrderRequest(List.of(new OrderItemRequest("Margherita", -1))));
        for (var request : requests) {
            assertFalse(command.canExecute(request));
            var result = command.execute(request);
            assertFalse(result.isSuccess());
            assertEquals("INVALID_ORDER", result.error().code());
        }
        verifyNoInteractions(service);
    }

    @Test
    void persistenceFailurePropagatesInsteadOfReturningSuccess() {
        var request = new CreateOrderRequest(List.of(new OrderItemRequest("Margherita", 1)));
        var failure = new IllegalStateException("Commit failed");
        when(service.create(request)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> command.execute(request)));
    }
}
