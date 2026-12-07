package com.awesomepizza.stream;

import com.awesomepizza.service.OrderStatusRefreshService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "orders.stream.reconciliation-enabled", matchIfMissing = true)
public class OrderStatusReconciler {
    private final OrderStatusRefreshService service;

    @Scheduled(fixedDelayString = "${orders.stream.reconciliation-interval-ms:60000}",
            initialDelayString = "${orders.stream.reconciliation-interval-ms:60000}")
    public void reconcile() {
        service.reconcile();
    }
}
