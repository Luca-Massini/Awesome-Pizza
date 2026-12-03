package com.awesomepizza.persistence.repository;

import com.awesomepizza.persistence.entity.ActiveOrderItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActiveOrderItemRepository
        extends JpaRepository<ActiveOrderItemEntity, Long> {
}
