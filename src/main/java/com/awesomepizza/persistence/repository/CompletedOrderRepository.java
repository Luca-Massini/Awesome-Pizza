package com.awesomepizza.persistence.repository;

import com.awesomepizza.persistence.entity.CompletedOrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompletedOrderRepository
        extends JpaRepository<CompletedOrderEntity, String> {
}
