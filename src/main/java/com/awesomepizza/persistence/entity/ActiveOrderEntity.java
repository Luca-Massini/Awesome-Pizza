package com.awesomepizza.persistence.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "active_orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ActiveOrderEntity {

    @Id
    private String id;

    @Enumerated(EnumType.STRING)
    private OrderState status;

    private OffsetDateTime createdAt;
    private OffsetDateTime confirmedAt;
    private OffsetDateTime claimedAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ActiveOrderItemEntity> items = new ArrayList<>();
}
