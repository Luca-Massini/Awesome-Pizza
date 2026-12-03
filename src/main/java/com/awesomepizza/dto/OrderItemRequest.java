package com.awesomepizza.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record OrderItemRequest(
        @NotEmpty String pizza,
        @NotNull Integer quantity
) {
}
