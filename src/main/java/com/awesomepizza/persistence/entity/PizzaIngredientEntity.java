package com.awesomepizza.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pizza_ingredients")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PizzaIngredientEntity {

    @Id
    @Column(name = "pizza_name")
    private String pizzaName;

    @OneToOne(optional = false)
    @MapsId
    @JoinColumn(name = "pizza_name", nullable = false)
    private PizzaEntity pizza;

    @Column(nullable = false, columnDefinition = "varchar(100)[]")
    private String[] ingredients;
}
