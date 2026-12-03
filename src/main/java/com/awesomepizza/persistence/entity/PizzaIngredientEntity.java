package com.awesomepizza.persistence.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pizza_ingredients")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PizzaIngredientEntity {

    @EmbeddedId
    private PizzaIngredientId id;

    @ManyToOne
    @MapsId("pizzaName")
    @JoinColumn(name = "pizza_name", nullable = false)
    private PizzaEntity pizza;
}
