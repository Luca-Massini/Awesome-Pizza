package com.awesomepizza.service;

import com.awesomepizza.dto.PizzaioloOrderResponse;
import com.awesomepizza.repository.KitchenQueueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GetKitchenQueueService {
    private final KitchenQueueRepository repository;

    @Transactional(readOnly = true)
    public List<PizzaioloOrderResponse> getOrders() {
        return repository.findWaitingOrders().stream()
                .map(order -> new PizzaioloOrderResponse(order.getId(), order.getStatus())).toList();
    }
}
