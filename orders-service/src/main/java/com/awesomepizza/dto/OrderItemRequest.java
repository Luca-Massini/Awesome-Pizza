package com.awesomepizza.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderItemRequest(
        @NotBlank String pizza,
        @NotNull @Positive Integer quantity
) {
}
