package com.awesomepizza.dto;

public record CreateOrderOperation(String idempotencyKey, CreateOrderRequest request) {
}
