package com.awesomepizza.persistence.repository;

import com.awesomepizza.persistence.entity.ActiveOrderEntity;
import com.awesomepizza.persistence.entity.OrderState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ActiveOrderRepository
        extends JpaRepository<ActiveOrderEntity, String> {

    List<ActiveOrderEntity> findByStatusOrderByConfirmedAtAscIdAsc(OrderState status);

    Optional<ActiveOrderEntity> findFirstByStatusOrderByConfirmedAtAscIdAsc(
            OrderState status);

    boolean existsByStatus(OrderState status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from ActiveOrderEntity o
            where o.status = :status
            order by o.confirmedAt asc, o.id asc
            """)
    List<ActiveOrderEntity> findByStatusForUpdate(
            @Param("status") OrderState status,
            org.springframework.data.domain.Pageable pageable);
}
