package com.awesomepizza.dto;

public record PizzaioloOrderResponse(
        String orderId,
        OrderStatus status
) {
}
