package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.repository.OrderStatusRepository;
import com.awesomepizza.stream.OrderStatusStreams;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
@RequiredArgsConstructor
public class StreamOrderStatusService {
    private final OrderStatusRepository repository;
    private final OrderStatusStreams streams;

    @Transactional(readOnly = true)
    public SseEmitter stream(String orderId) {
        return streams.subscribe(orderId, () -> {
            var order = repository.findById(orderId);
            if (order == null) {
                throw new OrderNotFoundException(orderId);
            }
            return new OrderStatusResponse(order.getId(), order.getStatus());
        });
    }
}
