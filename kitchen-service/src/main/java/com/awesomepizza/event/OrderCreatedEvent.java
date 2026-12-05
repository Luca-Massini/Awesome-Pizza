package com.awesomepizza.event;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.util.List;

public record OrderCreatedEvent(
        @NotNull @Pattern(regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        String orderId,
        @NotNull Instant createdAt,
        @NotEmpty List<@NotNull @Valid PizzaSnapshot> pizzas
) {
    public static final String TYPE = "ORDER_CREATED";

    public record PizzaSnapshot(
            @NotBlank String name,
            @Positive int quantity,
            @NotNull List<@NotBlank String> ingredients
    ) {
    }
}
