package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.repository.OrderStatusRepository;
import com.awesomepizza.stream.OrderStatusStreams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderStatusRefreshService {
    private final OrderStatusRepository repository;
    private final OrderStatusStreams streams;

    @Transactional(readOnly = true)
    public void refresh(String orderId) {
        if (!streams.hasSubscribers(orderId)) {
            return;
        }
        var order = repository.findById(orderId);
        if (order == null) {
            throw new OrderNotFoundException(orderId);
        }
        streams.sendStatus(new OrderStatusResponse(order.getId(), order.getStatus()));
    }

    @Transactional(readOnly = true)
    public void reconcile() {
        Set<String> ids = streams.subscribedOrderIds();
        if (ids.isEmpty()) {
            return;
        }
        var orders = repository.findByIds(ids);
        if (orders.size() != ids.size()) {
            log.warn("Some subscribed orders were not found during status reconciliation");
        }
        for (var order : orders) {
            streams.sendStatus(new OrderStatusResponse(order.getId(), order.getStatus()));
        }
    }
}
