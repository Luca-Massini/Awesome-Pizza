package com.awesomepizza.stream;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.OrderStatusResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

@Component
@Slf4j
public class OrderStatusStreams {
    private final Map<String, List<Subscription>> subscriptions = new HashMap<>();

    public synchronized SseEmitter subscribe(String orderId, Supplier<OrderStatusResponse> initialStatus) {
        OrderStatusResponse status = initialStatus.get();
        SseEmitter emitter = new SseEmitter(Duration.ofMinutes(30).toMillis());
        Subscription subscription = new Subscription(emitter);
        subscriptions.computeIfAbsent(orderId, ignored -> new ArrayList<>()).add(subscription);
        emitter.onCompletion(() -> remove(orderId, subscription));
        emitter.onTimeout(() -> {
            remove(orderId, subscription);
            emitter.complete();
        });
        emitter.onError(error -> remove(orderId, subscription));
        if (!send(orderId, subscription, status)) {
            throw new IllegalStateException("Could not send initial order status");
        }
        return emitter;
    }

    public synchronized Set<String> subscribedOrderIds() {
        return Set.copyOf(subscriptions.keySet());
    }

    public synchronized boolean hasSubscribers(String orderId) {
        return subscriptions.containsKey(orderId);
    }

    public synchronized void sendStatus(OrderStatusResponse status) {
        var clients = subscriptions.get(status.orderId());
        if (clients == null) {
            return;
        }
        for (var subscription : List.copyOf(clients)) {
            if (subscription.lastStatus == null || status.status().compareTo(subscription.lastStatus) > 0) {
                send(status.orderId(), subscription, status);
            }
        }
    }

    private boolean send(String orderId, Subscription subscription, OrderStatusResponse status) {
        try {
            subscription.emitter.send(SseEmitter.event().name("order-status").data(status, MediaType.APPLICATION_JSON));
            subscription.lastStatus = status.status();
            return true;
        } catch (IOException | IllegalStateException exception) {
            log.warn("Failed to send order status to stream for order {}", orderId, exception);
            remove(orderId, subscription);
            subscription.emitter.completeWithError(exception);
            return false;
        }
    }

    private synchronized void remove(String orderId, Subscription subscription) {
        var clients = subscriptions.get(orderId);
        if (clients != null) {
            clients.remove(subscription);
            if (clients.isEmpty()) {
                subscriptions.remove(orderId);
            }
        }
    }

    private static class Subscription {
        private final SseEmitter emitter;
        private OrderStatus lastStatus;

        private Subscription(SseEmitter emitter) {
            this.emitter = emitter;
        }
    }
}
