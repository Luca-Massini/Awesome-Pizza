package com.awesomepizza.entity;

import com.awesomepizza.dto.OrderStatus;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "kitchen_orders")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class KitchenOrder {
    @Id
    @Column(length = 36)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode pizzas;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "confirmed_at", nullable = false)
    private Instant confirmedAt;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    private long version;

    public KitchenOrder(String id, JsonNode pizzas, Instant createdAt, Instant confirmedAt) {
        this.id = id;
        this.pizzas = pizzas;
        this.createdAt = createdAt;
        this.confirmedAt = confirmedAt;
        status = OrderStatus.CONFIRMED;
    }

    public void claim(Instant now) {
        if (status != OrderStatus.CONFIRMED) {
            throw new IllegalStateException("Only confirmed orders can be claimed");
        }
        claimedAt = java.util.Objects.requireNonNull(now);
        status = OrderStatus.IN_PREPARATION;
    }

    public void complete(Instant now) {
        if (status != OrderStatus.IN_PREPARATION) {
            throw new IllegalStateException("Only orders in preparation can be completed");
        }
        completedAt = java.util.Objects.requireNonNull(now);
        status = OrderStatus.COMPLETED;
    }
}
