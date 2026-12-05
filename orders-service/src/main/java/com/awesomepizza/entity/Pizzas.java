package com.awesomepizza.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Entity
@Table(name = "pizzas")
@SecondaryTable(name = "pizza_ingredients",
        pkJoinColumns = @PrimaryKeyJoinColumn(name = "pizza_name"))
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class Pizzas {
    @Id
    @Column(length = 100)
    private String name;

    @Column(nullable = false)
    private boolean active;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(table = "pizza_ingredients", columnDefinition = "character varying(100) array")
    private String[] ingredients;

    public List<String> ingredientSnapshot() {
        if (ingredients == null) {
            throw new IllegalStateException("Missing ingredients for pizza: " + name);
        }
        return List.of(ingredients);
    }
}
