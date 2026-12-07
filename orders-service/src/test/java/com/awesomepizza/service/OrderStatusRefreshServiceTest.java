package com.awesomepizza.service;

import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.entity.ActiveOrder;
import com.awesomepizza.repository.OrderStatusRepository;
import com.awesomepizza.stream.OrderStatusStreams;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

class OrderStatusRefreshServiceTest {
    private final OrderStatusRepository repository = mock(OrderStatusRepository.class);
    private final OrderStatusStreams streams = mock(OrderStatusStreams.class);
    private final OrderStatusRefreshService service = new OrderStatusRefreshService(repository, streams);

    @Test
    void skipsDatabaseWhenThereAreNoLocalSubscribers() {
        service.refresh("order-1");
        service.reconcile();
        verifyNoInteractions(repository);
    }

    @Test
    void refreshReadsCurrentStatusRatherThanNotificationContents() {
        when(streams.hasSubscribers("order-1")).thenReturn(true);
        var completed = order("order-1", OrderStatus.COMPLETED);
        when(repository.findById("order-1")).thenReturn(completed);
        service.refresh("order-1");
        verify(streams).sendStatus(new OrderStatusResponse("order-1", OrderStatus.COMPLETED));
    }

    @Test
    void missingSubscribedOrderIsReported() {
        when(streams.hasSubscribers("order-1")).thenReturn(true);
        assertThrows(OrderNotFoundException.class, () -> service.refresh("order-1"));
    }

    @Test
    void eachPodOnlyReadsTheDatabaseWhenItHasLocalSubscribers() {
        var otherStreams = mock(OrderStatusStreams.class);
        var otherService = new OrderStatusRefreshService(repository, otherStreams);
        when(streams.hasSubscribers("order-1")).thenReturn(true);
        var confirmed = order("order-1", OrderStatus.CONFIRMED);
        when(repository.findById("order-1")).thenReturn(confirmed);

        service.refresh("order-1");
        otherService.refresh("order-1");

        verify(repository, times(1)).findById("order-1");
        verify(streams).sendStatus(new OrderStatusResponse("order-1", OrderStatus.CONFIRMED));
        verify(otherStreams, never()).sendStatus(any());
    }

    @Test
    void bothPodsRefreshWhenBothHaveSubscribers() {
        var otherStreams = mock(OrderStatusStreams.class);
        var otherService = new OrderStatusRefreshService(repository, otherStreams);
        when(streams.hasSubscribers("order-1")).thenReturn(true);
        when(otherStreams.hasSubscribers("order-1")).thenReturn(true);
        var confirmed = order("order-1", OrderStatus.CONFIRMED);
        when(repository.findById("order-1")).thenReturn(confirmed);

        service.refresh("order-1");
        otherService.refresh("order-1");

        var expected = new OrderStatusResponse("order-1", OrderStatus.CONFIRMED);
        verify(streams).sendStatus(expected);
        verify(otherStreams).sendStatus(expected);
        verify(repository, times(2)).findById("order-1");
    }

    @Test
    void refreshPropagatesDatabaseErrorsWithoutSendingAnUpdate() {
        when(streams.hasSubscribers("order-1")).thenReturn(true);
        var failure = new IllegalStateException("database unavailable");
        when(repository.findById("order-1")).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.refresh("order-1")));
        verify(streams, never()).sendStatus(any());
    }

    @Test
    void reconciliationPropagatesDatabaseErrorsWithoutSendingAnUpdate() {
        Set<String> ids = Set.of("order-1");
        when(streams.subscribedOrderIds()).thenReturn(ids);
        var failure = new IllegalStateException("database unavailable");
        when(repository.findByIds(ids)).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalStateException.class, service::reconcile));
        verify(streams, never()).sendStatus(any());
    }

    @Test
    void reconciliationReadsSubscribedOrdersTogether() {
        Set<String> ids = Set.of("order-1", "order-2");
        when(streams.subscribedOrderIds()).thenReturn(ids);
        var orders = List.of(
                order("order-1", OrderStatus.CONFIRMED),
                order("order-2", OrderStatus.COMPLETED));
        when(repository.findByIds(ids)).thenReturn(orders);
        service.reconcile();
        verify(streams).sendStatus(new OrderStatusResponse("order-1", OrderStatus.CONFIRMED));
        verify(streams).sendStatus(new OrderStatusResponse("order-2", OrderStatus.COMPLETED));
    }

    @Test
    void reconciliationStillUpdatesExistingOrdersWhenAnotherIsMissing() {
        Set<String> ids = Set.of("order-1", "missing");
        when(streams.subscribedOrderIds()).thenReturn(ids);
        var confirmed = order("order-1", OrderStatus.CONFIRMED);
        when(repository.findByIds(ids)).thenReturn(List.of(confirmed));
        service.reconcile();
        verify(streams).sendStatus(new OrderStatusResponse("order-1", OrderStatus.CONFIRMED));
    }

    private ActiveOrder order(String id, OrderStatus status) {
        var order = mock(ActiveOrder.class);
        when(order.getId()).thenReturn(id);
        when(order.getStatus()).thenReturn(status);
        return order;
    }
}
