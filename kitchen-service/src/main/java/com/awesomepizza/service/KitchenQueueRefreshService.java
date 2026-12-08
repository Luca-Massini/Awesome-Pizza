package com.awesomepizza.service;

import com.awesomepizza.stream.KitchenQueueStreams;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class KitchenQueueRefreshService {
    private final GetKitchenQueueService queue;
    private final KitchenQueueStreams streams;

    public void refresh() {
        streams.refresh(queue::getOrders);
    }
}
