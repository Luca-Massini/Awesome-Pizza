package com.awesomepizza.repository;

import com.awesomepizza.entity.OutboxEvent;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class OutboxRepository {
    private final EntityManager entityManager;

    @Transactional(propagation = Propagation.MANDATORY)
    public void save(OutboxEvent event) {
        entityManager.persist(event);
        entityManager.flush();
    }
}
