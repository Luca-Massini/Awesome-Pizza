package com.awesomepizza.stream;

import com.awesomepizza.service.KitchenQueueRefreshService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "kitchen.stream.reconciliation-enabled", matchIfMissing = true)
public class KitchenQueueReconciler {
    private final KitchenQueueRefreshService service;

    @Scheduled(fixedDelayString = "${kitchen.stream.reconciliation-interval-ms:60000}",
            initialDelayString = "${kitchen.stream.reconciliation-interval-ms:60000}")
    public void reconcile() {
        service.refresh();
    }
}
