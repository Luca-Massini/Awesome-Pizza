package com.awesomepizza.stream;

import com.awesomepizza.dto.KitchenQueueOrderResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Component
@Slf4j
public class KitchenQueueStreams {
    private final List<Subscription> subscriptions = new ArrayList<>();

    public synchronized SseEmitter subscribe(Supplier<List<KitchenQueueOrderResponse>> queue) {
        List<KitchenQueueOrderResponse> snapshot = queue.get();
        var emitter = new SseEmitter(Duration.ofMinutes(30).toMillis());
        var subscription = new Subscription(emitter);
        subscriptions.add(subscription);
        emitter.onCompletion(() -> remove(subscription));
        emitter.onTimeout(() -> {
            remove(subscription);
            emitter.complete();
        });
        emitter.onError(error -> remove(subscription));
        if (!sendSnapshot(subscription, snapshot)) {
            throw new IllegalStateException("Could not send initial kitchen queue");
        }
        return emitter;
    }

    public synchronized void refresh(Supplier<List<KitchenQueueOrderResponse>> queue) {
        if (subscriptions.isEmpty()) {
            return;
        }
        List<KitchenQueueOrderResponse> snapshot = queue.get();
        for (var subscription : List.copyOf(subscriptions)) {
            if (!snapshot.equals(subscription.lastSnapshot)) {
                sendSnapshot(subscription, snapshot);
            }
        }
    }

    private boolean sendSnapshot(Subscription subscription, List<KitchenQueueOrderResponse> snapshot) {
        try {
            subscription.emitter.send(SseEmitter.event().name("queue").data(snapshot, MediaType.APPLICATION_JSON));
            subscription.lastSnapshot = List.copyOf(snapshot);
            return true;
        } catch (IOException | IllegalStateException exception) {
            fail(subscription, exception);
            return false;
        }
    }

    private void fail(Subscription subscription, Exception exception) {
        log.warn("Failed to send kitchen queue stream event", exception);
        remove(subscription);
        subscription.emitter.completeWithError(exception);
    }

    private synchronized void remove(Subscription subscription) {
        subscriptions.remove(subscription);
    }

    private static class Subscription {
        private final SseEmitter emitter;
        private List<KitchenQueueOrderResponse> lastSnapshot;

        private Subscription(SseEmitter emitter) {
            this.emitter = emitter;
        }
    }
}
