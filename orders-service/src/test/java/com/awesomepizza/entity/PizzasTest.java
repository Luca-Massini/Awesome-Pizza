package com.awesomepizza.entity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=none")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Sql("/order-test-data.sql")
class PizzasTest {
    @Autowired TestEntityManager entityManager;

    @Test
    void readsCatalogAndIngredientsFromExistingTables() {
        var pizza = entityManager.find(Pizzas.class, "Margherita");
        assertEquals("Margherita", pizza.getName());
        assertTrue(pizza.isActive());
        assertEquals(List.of("Pomodoro", "Mozzarella", "Basilico"), pizza.ingredientSnapshot());
        assertFalse(entityManager.find(Pizzas.class, "Carbonara").isActive());
    }

    @Test
    void snapshotIsImmutableAndIndependentOfEntityArray() {
        var pizza = entityManager.find(Pizzas.class, "Margherita");
        var snapshot = pizza.ingredientSnapshot();
        pizza.getIngredients()[0] = "Changed";
        assertEquals("Pomodoro", snapshot.getFirst());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add("Extra"));
    }

    @Test
    void missingIngredientsAreAnExplicitDataError() {
        var pizza = entityManager.find(Pizzas.class, "Margherita");
        ReflectionTestUtils.setField(pizza, "ingredients", null);
        assertThrows(IllegalStateException.class, pizza::ingredientSnapshot);
    }
}
