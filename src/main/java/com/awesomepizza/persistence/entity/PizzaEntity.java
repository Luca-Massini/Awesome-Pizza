package com.awesomepizza.persistence.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pizzas")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PizzaEntity {

    @Id
    private String name;

    private boolean active;

    @OneToOne(mappedBy = "pizza", cascade = CascadeType.ALL, orphanRemoval = true)
    private PizzaIngredientEntity ingredients;
}
