package com.awesomepizza.event;

import com.awesomepizza.event.OrderCreatedEvent.PizzaSnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PizzaSnapshotTest {
    @Test
    void preservesPizzaNameQuantityAndIngredients() {
        var snapshot = new PizzaSnapshot("Margherita", 2, List.of("Pomodoro", "Mozzarella"));
        assertEquals("Margherita", snapshot.name());
        assertEquals(2, snapshot.quantity());
        assertEquals(List.of("Pomodoro", "Mozzarella"), snapshot.ingredients());
        assertEquals(snapshot, new PizzaSnapshot("Margherita", 2, List.of("Pomodoro", "Mozzarella")));
    }
}
