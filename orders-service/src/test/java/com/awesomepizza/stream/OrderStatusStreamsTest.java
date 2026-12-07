package com.awesomepizza.stream;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.OrderStatusResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrderStatusStreamsTest {
    private final OrderStatusStreams streams = new OrderStatusStreams();

    @Test
    void sendsInitialStatusAndOnlyNewerStatusesToMatchingClients() throws Exception {
        try (var emitters = mockConstruction(SseEmitter.class, (emitter, context) ->
                assertEquals(Duration.ofMinutes(30).toMillis(), context.arguments().getFirst()))) {
            var first = streams.subscribe("order-1", () -> status("order-1", OrderStatus.PENDING_CONFIRMATION));
            var second = streams.subscribe("order-1", () -> status("order-1", OrderStatus.CONFIRMED));
            var other = streams.subscribe("order-2", () -> status("order-2", OrderStatus.PENDING_CONFIRMATION));
            assertEquals(3, emitters.constructed().size());

            streams.sendStatus(status("missing", OrderStatus.CONFIRMED));
            streams.sendStatus(status("order-1", OrderStatus.CONFIRMED));
            streams.sendStatus(status("order-1", OrderStatus.PENDING_CONFIRMATION));
            streams.sendStatus(status("order-1", OrderStatus.IN_PREPARATION));
            streams.sendStatus(status("order-1", OrderStatus.IN_PREPARATION));

            verify(first, times(3)).send(any(SseEmitter.SseEventBuilder.class));
            verify(second, times(2)).send(any(SseEmitter.SseEventBuilder.class));
            verify(other, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void completedTimedOutAndFailedConnectionsAreRemoved() throws Exception {
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var completed = streams.subscribe("order-1", () -> status("order-1", OrderStatus.PENDING_CONFIRMATION));
            var timedOut = streams.subscribe("order-1", () -> status("order-1", OrderStatus.PENDING_CONFIRMATION));
            var failed = streams.subscribe("order-1", () -> status("order-1", OrderStatus.PENDING_CONFIRMATION));
            var active = streams.subscribe("order-1", () -> status("order-1", OrderStatus.PENDING_CONFIRMATION));

            var completion = ArgumentCaptor.forClass(Runnable.class);
            verify(completed).onCompletion(completion.capture());
            completion.getValue().run();
            var timeout = ArgumentCaptor.forClass(Runnable.class);
            verify(timedOut).onTimeout(timeout.capture());
            timeout.getValue().run();
            @SuppressWarnings("unchecked")
            var error = ArgumentCaptor.forClass(Consumer.class);
            verify(failed).onError(error.capture());
            error.getValue().accept(new IOException("disconnected"));

            streams.sendStatus(status("order-1", OrderStatus.CONFIRMED));
            verify(timedOut).complete();
            verify(completed, times(1)).send(any(SseEmitter.SseEventBuilder.class));
            verify(timedOut, times(1)).send(any(SseEmitter.SseEventBuilder.class));
            verify(failed, times(1)).send(any(SseEmitter.SseEventBuilder.class));
            verify(active, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void failedUpdateRemovesOnlyAffectedConnection() throws Exception {
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var broken = streams.subscribe("order-1", () -> status("order-1", OrderStatus.PENDING_CONFIRMATION));
            var healthy = streams.subscribe("order-1", () -> status("order-1", OrderStatus.PENDING_CONFIRMATION));
            var failure = new IOException("disconnected");
            doThrow(failure).when(broken).send(any(SseEmitter.SseEventBuilder.class));

            streams.sendStatus(status("order-1", OrderStatus.CONFIRMED));
            streams.sendStatus(status("order-1", OrderStatus.IN_PREPARATION));

            verify(broken, times(2)).send(any(SseEmitter.SseEventBuilder.class));
            verify(broken).completeWithError(failure);
            verify(healthy, times(3)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void initialSendFailureClosesConnectionAndIsReported() throws Exception {
        var failure = new IOException("disconnected");
        try (var emitters = mockConstruction(SseEmitter.class, (emitter, context) ->
                doThrow(failure).when(emitter).send(any(SseEmitter.SseEventBuilder.class)))) {
            var error = assertThrows(IllegalStateException.class,
                    () -> streams.subscribe("order-1", () -> status("order-1", OrderStatus.PENDING_CONFIRMATION)));
            assertEquals("Could not send initial order status", error.getMessage());
            streams.sendStatus(status("order-1", OrderStatus.CONFIRMED));
            var emitter = emitters.constructed().getFirst();
            verify(emitter, times(1)).send(any(SseEmitter.SseEventBuilder.class));
            verify(emitter).completeWithError(failure);
        }
    }

    @Test
    void failedInitialLookupCreatesNoEmitter() {
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var failure = new IllegalStateException("Database unavailable");
            assertSame(failure, assertThrows(IllegalStateException.class,
                    () -> streams.subscribe("order-1", () -> { throw failure; })));
            assertTrue(emitters.constructed().isEmpty());
        }
    }

    @Test
    void tracksEachOrderUntilItsLastSubscriberDisconnects() {
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var first = streams.subscribe("order-1", () -> status("order-1", OrderStatus.CONFIRMED));
            var second = streams.subscribe("order-1", () -> status("order-1", OrderStatus.CONFIRMED));
            var other = streams.subscribe("order-2", () -> status("order-2", OrderStatus.CONFIRMED));
            var snapshot = streams.subscribedOrderIds();

            var firstCompletion = ArgumentCaptor.forClass(Runnable.class);
            verify(first).onCompletion(firstCompletion.capture());
            firstCompletion.getValue().run();
            assertTrue(streams.hasSubscribers("order-1"));

            var secondCompletion = ArgumentCaptor.forClass(Runnable.class);
            verify(second).onCompletion(secondCompletion.capture());
            secondCompletion.getValue().run();
            assertFalse(streams.hasSubscribers("order-1"));
            assertEquals(Set.of("order-2"), streams.subscribedOrderIds());
            assertEquals(Set.of("order-1", "order-2"), snapshot);

            var otherCompletion = ArgumentCaptor.forClass(Runnable.class);
            verify(other).onCompletion(otherCompletion.capture());
            otherCompletion.getValue().run();
            assertTrue(streams.subscribedOrderIds().isEmpty());
        }

    }

    @Test
    void duplicateDisconnectCallbacksLeaveOtherOrdersUntouched() {
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var closed = streams.subscribe("order-1", () -> status("order-1", OrderStatus.CONFIRMED));
            streams.subscribe("order-2", () -> status("order-2", OrderStatus.CONFIRMED));
            var completion = ArgumentCaptor.forClass(Runnable.class);
            verify(closed).onCompletion(completion.capture());

            completion.getValue().run();
            completion.getValue().run();

            assertFalse(streams.hasSubscribers("order-1"));
            assertEquals(Set.of("order-2"), streams.subscribedOrderIds());
        }
    }

    @Test
    void independentPodsNotifyOnlyTheirOwnSubscribers() throws Exception {
        var otherPod = new OrderStatusStreams();
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var first = streams.subscribe("order-1", () -> status("order-1", OrderStatus.CONFIRMED));
            var second = otherPod.subscribe("order-1", () -> status("order-1", OrderStatus.CONFIRMED));

            streams.sendStatus(status("order-1", OrderStatus.IN_PREPARATION));
            verify(first, times(2)).send(any(SseEmitter.SseEventBuilder.class));
            verify(second, times(1)).send(any(SseEmitter.SseEventBuilder.class));

            otherPod.sendStatus(status("order-1", OrderStatus.IN_PREPARATION));
            verify(second, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    @Test
    void reconnectUsesCurrentSnapshotAndIgnoresOlderUpdates() throws Exception {
        try (var emitters = mockConstruction(SseEmitter.class)) {
            var old = streams.subscribe("order-1", () -> status("order-1", OrderStatus.CONFIRMED));
            var completion = ArgumentCaptor.forClass(Runnable.class);
            verify(old).onCompletion(completion.capture());
            completion.getValue().run();

            var reconnected = streams.subscribe("order-1", () -> status("order-1", OrderStatus.COMPLETED));
            streams.sendStatus(status("order-1", OrderStatus.IN_PREPARATION));
            streams.sendStatus(status("order-1", OrderStatus.COMPLETED));
            verify(old, times(1)).send(any(SseEmitter.SseEventBuilder.class));
            verify(reconnected, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        }
    }

    private OrderStatusResponse status(String orderId, OrderStatus status) {
        return new OrderStatusResponse(orderId, status);
    }
}
