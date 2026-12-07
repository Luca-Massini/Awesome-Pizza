package com.awesomepizza.command;

import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.CreateOrderOperation;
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
import java.util.UUID;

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
        var key = UUID.randomUUID();
        var operation = new CreateOrderOperation(key.toString(), request);
        var response = new OrderAcceptedResponse("order-1", OrderStatus.PENDING_CONFIRMATION);
        when(service.create(key, request)).thenReturn(response);

        assertTrue(command.canExecute(operation));
        verifyNoInteractions(service);
        assertSame(response, command.execute(operation).data());
        verify(service).create(key, request);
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
            var operation = new CreateOrderOperation(UUID.randomUUID().toString(), request);
            assertFalse(command.canExecute(operation));
            var result = command.execute(operation);
            assertFalse(result.isSuccess());
            assertEquals("INVALID_ORDER", result.error().code());
        }
        verifyNoInteractions(service);
    }

    @Test
    void persistenceFailurePropagatesInsteadOfReturningSuccess() {
        var request = new CreateOrderRequest(List.of(new OrderItemRequest("Margherita", 1)));
        var key = UUID.randomUUID();
        var failure = new IllegalStateException("Commit failed");
        when(service.create(key, request)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> command.execute(new CreateOrderOperation(key.toString(), request))));
    }

    @Test
    void rejectsMissingAndInvalidKeys() {
        var request = new CreateOrderRequest(List.of(new OrderItemRequest("Margherita", 1)));
        assertEquals("INVALID_IDEMPOTENCY_KEY", command.execute(null).error().code());
        for (String key : Arrays.asList(null, "", " ", "not-a-uuid", "1-1-1-1-1")) {
            assertEquals("INVALID_IDEMPOTENCY_KEY", command.execute(new CreateOrderOperation(key, request)).error().code());
        }
        verifyNoInteractions(service);
    }
}
