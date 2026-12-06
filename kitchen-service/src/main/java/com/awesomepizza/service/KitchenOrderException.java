package com.awesomepizza.service;

public class KitchenOrderException extends RuntimeException {
    public enum Reason {
        ORDER_NOT_FOUND, ORDER_ALREADY_IN_PREPARATION, ORDER_NOT_IN_PREPARATION
    }

    private final Reason reason;

    public KitchenOrderException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
