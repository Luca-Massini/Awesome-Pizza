package com.awesomepizza.persistence.repository;

import com.awesomepizza.persistence.entity.PizzaIngredientEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PizzaIngredientRepository
        extends JpaRepository<PizzaIngredientEntity, String> {
}
