package com.awesomepizza.dto;

import java.util.List;

public record ClaimedOrderResponse(
        String orderId,
        OrderStatus status,
        List<PizzaResponse> pizzas
) {
}
