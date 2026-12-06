package com.awesomepizza.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processed_kitchen_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProcessedKitchenEvent {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private ActiveOrder order;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    public ProcessedKitchenEvent(UUID id, ActiveOrder order, Instant processedAt) {
        this.id = id;
        this.order = order;
        this.processedAt = processedAt;
    }
}
