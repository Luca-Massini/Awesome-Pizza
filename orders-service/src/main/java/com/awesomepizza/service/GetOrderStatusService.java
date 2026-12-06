package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.repository.OrderStatusRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetOrderStatusService {
    private final OrderStatusRepository repository;

    @Transactional(readOnly = true)
    public OrderStatusResponse getStatus(String orderId) {
        ActiveOrder order = repository.findById(orderId);
        if (order == null) {
            throw new OrderNotFoundException(orderId);
        }
        return new OrderStatusResponse(order.getId(), order.getStatus());
    }
}
