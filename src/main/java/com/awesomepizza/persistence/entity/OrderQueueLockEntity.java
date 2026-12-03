package com.awesomepizza.persistence.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "order_queue_lock")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderQueueLockEntity {

    @Id
    private Byte id;
}
