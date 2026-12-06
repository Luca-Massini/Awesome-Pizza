package com.awesomepizza.entity;

import com.awesomepizza.dto.OrderStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "active_orders")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class ActiveOrder {
    @Id
    @Column(length = 36)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    private List<ActiveOrderItem> items = new ArrayList<>();

    public ActiveOrder(String id, Instant createdAt) {
        this.id = id;
        this.createdAt = createdAt;
        status = OrderStatus.PENDING_CONFIRMATION;
    }

    public void addItem(Pizzas pizza, int quantity) {
        items.add(new ActiveOrderItem(this, pizza, quantity));
    }

    public void applyKitchenStatus(OrderStatus nextStatus, Instant occurredAt) {
        switch (nextStatus) {
            case CONFIRMED -> {
                if (status != OrderStatus.PENDING_CONFIRMATION) {
                    throw new IllegalArgumentException("Expected pending confirmation");
                }
                confirmedAt = java.util.Objects.requireNonNull(occurredAt);
            }
            case IN_PREPARATION -> {
                if (status != OrderStatus.CONFIRMED) {
                    throw new IllegalArgumentException("Expected confirmed order");
                }
                claimedAt = java.util.Objects.requireNonNull(occurredAt);
            }
            case COMPLETED -> {
                if (status != OrderStatus.IN_PREPARATION) {
                    throw new IllegalArgumentException("Expected order in preparation");
                }
                completedAt = java.util.Objects.requireNonNull(occurredAt);
            }
            default -> throw new IllegalArgumentException("Invalid kitchen status");
        }
        status = nextStatus;
    }
}
