package com.awesomepizza.service;

import com.awesomepizza.dto.KitchenQueueOrderResponse;
import com.awesomepizza.repository.KitchenQueueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GetKitchenQueueService {
    private final KitchenQueueRepository repository;
    private final KitchenOrderPizzaMapper pizzaMapper;

    @Transactional(readOnly = true)
    public List<KitchenQueueOrderResponse> getOrders() {
        return repository.findWaitingOrders().stream()
                .map(order -> new KitchenQueueOrderResponse(
                        order.getId(), order.getStatus(), pizzaMapper.toPizzaResponses(order)))
                .toList();
    }
}
