package com.awesomepizza.persistence.repository;

import com.awesomepizza.persistence.entity.OrderQueueLockEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface OrderQueueLockRepository
        extends JpaRepository<OrderQueueLockEntity, Byte> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OrderQueueLockEntity> findById(Byte id);
}
