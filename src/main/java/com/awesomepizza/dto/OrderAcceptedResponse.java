package com.awesomepizza.dto;

public record OrderAcceptedResponse(
        String orderId,
        OrderStatus status
) {
}
