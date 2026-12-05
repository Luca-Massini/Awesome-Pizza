package com.awesomepizza.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderCreatedEventTest {
    @Test
    void preservesWireContractAndValidatesNestedPizzas() throws Exception {
        var event = new OrderCreatedEvent(UUID.randomUUID().toString(), Instant.now(),
                List.of(new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Mozzarella"))));
        var mapper = new ObjectMapper().findAndRegisterModules();
        assertEquals(event, mapper.readValue(mapper.writeValueAsString(event), OrderCreatedEvent.class));
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertTrue(factory.getValidator().validate(event).isEmpty());
            var invalid = new OrderCreatedEvent(event.orderId(), event.createdAt(),
                    List.of(new OrderCreatedEvent.PizzaSnapshot(" ", 0, List.of())));
            assertFalse(factory.getValidator().validate(invalid).isEmpty());
        }
    }
}
