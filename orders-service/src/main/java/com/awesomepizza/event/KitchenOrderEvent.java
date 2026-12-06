package com.awesomepizza.event;

import com.awesomepizza.dto.OrderStatus;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;

@JsonIgnoreProperties(value = "sequence")
public record KitchenOrderEvent(
        @NotNull @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") String orderId,
        @NotNull OrderStatus status,
        @NotNull Instant occurredAt) {
}
