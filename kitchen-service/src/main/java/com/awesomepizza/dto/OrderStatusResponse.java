package com.awesomepizza.dto;

public record OrderStatusResponse(
        String orderId,
        OrderStatus status
) {
}
