package com.awesomepizza.dto;

import java.util.List;

public record KitchenQueueOrderResponse(
        String orderId,
        OrderStatus status,
        List<PizzaResponse> pizzas
) {
}
