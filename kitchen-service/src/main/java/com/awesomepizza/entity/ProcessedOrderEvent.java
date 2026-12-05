package com.awesomepizza.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "kitchen_processed_events")
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class ProcessedOrderEvent {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private KitchenOrder order;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    public ProcessedOrderEvent(UUID id, KitchenOrder order, Instant processedAt) {
        this.id = id;
        this.order = order;
        this.processedAt = processedAt;
    }
}
