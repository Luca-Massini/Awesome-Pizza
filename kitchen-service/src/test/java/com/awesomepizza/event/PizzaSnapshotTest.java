package com.awesomepizza.event;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PizzaSnapshotTest {
    @Test
    void preservesSnapshotWithoutKitchenCatalogLookup() {
        var pizza = new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Mozzarella"));
        assertEquals("Margherita", pizza.name());
        assertEquals(2, pizza.quantity());
        assertEquals(List.of("Mozzarella"), pizza.ingredients());
    }
}
