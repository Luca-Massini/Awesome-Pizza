package com.awesomepizza.persistence.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "pizzas")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PizzaEntity {

    @Id
    private String name;

    private boolean active;

    @OneToMany(mappedBy = "pizza", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<PizzaIngredientEntity> ingredients = new LinkedHashSet<>();
}
