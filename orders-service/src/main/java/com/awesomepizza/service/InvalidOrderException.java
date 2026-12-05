package com.awesomepizza.service;

public class InvalidOrderException extends RuntimeException {
    public enum Reason {
        PIZZA_NOT_FOUND,
        PIZZA_NOT_ON_MENU
    }

    private final Reason reason;

    public InvalidOrderException(Reason reason, String pizzaName) {
        super(switch (reason) {
            case PIZZA_NOT_FOUND -> "Pizza does not exist: " + pizzaName;
            case PIZZA_NOT_ON_MENU -> "Pizza is not on the menu: " + pizzaName;
        });
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
