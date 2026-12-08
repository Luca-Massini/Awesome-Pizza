package com.awesomepizza.service;

import com.awesomepizza.stream.KitchenQueueStreams;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
@RequiredArgsConstructor
public class StreamKitchenQueueService {
    private final GetKitchenQueueService queue;
    private final KitchenQueueStreams streams;

    public SseEmitter stream() {
        return streams.subscribe(queue::getOrders);
    }
}
