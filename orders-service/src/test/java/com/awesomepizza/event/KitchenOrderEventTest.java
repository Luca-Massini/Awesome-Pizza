package com.awesomepizza.event;

import com.awesomepizza.dto.OrderStatus;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class KitchenOrderEventTest {
    @Test
    void validatesRequiredFieldsAndCanonicalOrderId() {
        var validator = Validation.buildDefaultValidatorFactory().getValidator();
        assertTrue(validator.validate(new KitchenOrderEvent(UUID.randomUUID().toString(),
                OrderStatus.CONFIRMED, Instant.now())).isEmpty());
        assertFalse(validator.validate(new KitchenOrderEvent("bad", null, null)).isEmpty());
    }
}
