package com.awesomepizza.persistence.repository;

import com.awesomepizza.persistence.entity.CompletedOrderItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompletedOrderItemRepository
        extends JpaRepository<CompletedOrderItemEntity, Long> {
}
