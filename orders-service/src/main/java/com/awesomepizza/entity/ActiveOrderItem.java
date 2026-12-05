package com.awesomepizza.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "active_order_items")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class ActiveOrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private ActiveOrder order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pizza_name", nullable = false)
    private Pizzas pizza;

    @Column(nullable = false)
    private int quantity;

    public ActiveOrderItem(ActiveOrder order, Pizzas pizza, int quantity) {
        this.order = order;
        this.pizza = pizza;
        this.quantity = quantity;
    }
}
