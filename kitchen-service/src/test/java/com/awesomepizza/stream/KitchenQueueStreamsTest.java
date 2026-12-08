package com.awesomepizza.stream;

import com.awesomepizza.dto.KitchenQueueOrderResponse;
import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.PizzaResponse;
import com.awesomepizza.service.GetKitchenQueueService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KitchenQueueStreamsTest {
    private final GetKitchenQueueService queue = mock(GetKitchenQueueService.class);
    private final KitchenQueueStreams streams = new KitchenQueueStreams();
    private final List<KitchenQueueOrderResponse> snapshot = List.of(new KitchenQueueOrderResponse(
            "order", OrderStatus.CONFIRMED, List.of(new PizzaResponse("Margherita", 2, List.of("Mozzarella")))));

    @Test
    void emitsInitialAndChangedSnapshotsButSuppressesDuplicates() throws Exception {
        when(queue.getOrders()).thenReturn(List.of(), snapshot, snapshot, List.of());
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var emitter = streams.subscribe(queue::getOrders);
            streams.refresh(queue::getOrders);
            streams.refresh(queue::getOrders);
            streams.refresh(queue::getOrders);
            verify(emitter, times(3)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void twoPodsEachRefreshFromSharedDatabase() throws Exception {
        when(queue.getOrders()).thenReturn(List.of(), List.of(), snapshot, snapshot);
        var otherPod = new KitchenQueueStreams();
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var first = streams.subscribe(queue::getOrders);
            var second = otherPod.subscribe(queue::getOrders);
            streams.refresh(queue::getOrders);
            verify(first, times(2)).send(any(SseEmitter.SseEventBuilder.class));
            verify(second, times(1)).send(any(SseEmitter.SseEventBuilder.class));
            otherPod.refresh(queue::getOrders);
            verify(second, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void failedClientIsRemovedWithoutAffectingOtherSubscribers() throws Exception {
        when(queue.getOrders()).thenReturn(List.of(), List.of(), snapshot, List.of());
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var failed = streams.subscribe(queue::getOrders);
            var healthy = streams.subscribe(queue::getOrders);
            var error = new IOException("client disconnected");
            doThrow(error).when(failed).send(any(SseEmitter.SseEventBuilder.class));
            streams.refresh(queue::getOrders);
            streams.refresh(queue::getOrders);
            verify(failed).completeWithError(error);
            verify(failed, times(2)).send(any(SseEmitter.SseEventBuilder.class));
            verify(healthy, times(3)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void completionTimeoutAndErrorRemoveSubscribersAndAvoidUnneededReads() {
        when(queue.getOrders()).thenReturn(List.of());
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var completed = streams.subscribe(queue::getOrders);
            var timedOut = streams.subscribe(queue::getOrders);
            var failed = streams.subscribe(queue::getOrders);
            var completion = ArgumentCaptor.forClass(Runnable.class);
            var timeout = ArgumentCaptor.forClass(Runnable.class);
            @SuppressWarnings("unchecked")
            var error = ArgumentCaptor.forClass(Consumer.class);
            verify(completed).onCompletion(completion.capture());
            verify(timedOut).onTimeout(timeout.capture());
            verify(failed).onError(error.capture());
            completion.getValue().run();
            timeout.getValue().run();
            error.getValue().accept(new IOException("closed"));
            reset(queue);
            streams.refresh(queue::getOrders);
            verifyNoInteractions(queue);
            verify(timedOut).complete();
        }
    }

    @Test
    void initialSendFailureIsReportedAndSubscriptionRemoved() throws Exception {
        when(queue.getOrders()).thenReturn(snapshot);
        var error = new IOException("disconnected");
        try (var emitters = mockConstruction(SseEmitter.class,
                (emitter, context) -> doThrow(error).when(emitter).send(any(SseEmitter.SseEventBuilder.class)))) {
            assertThrows(IllegalStateException.class, () -> streams.subscribe(queue::getOrders));
            verify(emitters.constructed().getFirst()).completeWithError(error);
            reset(queue);
            streams.refresh(queue::getOrders);
            verifyNoInteractions(queue);
        }
    }

    @Test
    void failedDatabaseReadPropagatesWithoutCreatingSubscription() {
        when(queue.getOrders()).thenThrow(new IllegalStateException("database unavailable"));
        try (var emitters = mockConstruction(SseEmitter.class)) {
            assertThrows(IllegalStateException.class, () -> streams.subscribe(queue::getOrders));
            assertTrue(emitters.constructed().isEmpty());
        }
    }

    @Test
    void reconnectReceivesCurrentSnapshotAndRemovedCallbacksAreIdempotent() throws Exception {
        when(queue.getOrders()).thenReturn(List.of(), snapshot, snapshot);
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var old = streams.subscribe(queue::getOrders);
            var completion = ArgumentCaptor.forClass(Runnable.class);
            verify(old).onCompletion(completion.capture());
            completion.getValue().run();
            completion.getValue().run();
            var reconnected = streams.subscribe(queue::getOrders);
            streams.refresh(queue::getOrders);
            verify(old, times(1)).send(any(SseEmitter.SseEventBuilder.class));
            verify(reconnected, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void illegalStateOnSendRemovesOnlyBrokenClient() throws Exception {
        when(queue.getOrders()).thenReturn(List.of(), List.of(), snapshot);
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var broken = streams.subscribe(queue::getOrders);
            var healthy = streams.subscribe(queue::getOrders);
            var failure = new IllegalStateException("response closed");
            doThrow(failure).when(broken).send(any(SseEmitter.SseEventBuilder.class));
            streams.refresh(queue::getOrders);
            verify(broken).completeWithError(failure);
            verify(healthy, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }
}
