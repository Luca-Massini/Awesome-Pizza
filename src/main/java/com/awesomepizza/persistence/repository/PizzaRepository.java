package com.awesomepizza.persistence.repository;

import com.awesomepizza.persistence.entity.PizzaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PizzaRepository extends JpaRepository<PizzaEntity, String> {

    Optional<PizzaEntity> findByNameAndActiveTrue(String name);
}
