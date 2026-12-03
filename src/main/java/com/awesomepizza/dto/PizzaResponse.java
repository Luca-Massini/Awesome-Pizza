package com.awesomepizza.dto;

import java.util.List;

public record PizzaResponse(
        String name,
        Integer quantity,
        List<String> ingredients
) {
}
