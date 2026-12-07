package com.awesomepizza.stream;

import com.awesomepizza.service.OrderStatusRefreshService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class OrderStatusReconcilerTest {
    private final OrderStatusRefreshService service = mock(OrderStatusRefreshService.class);
    private final OrderStatusReconciler reconciler = new OrderStatusReconciler(service);

    @Test
    void delegatesThePeriodicCheck() {
        reconciler.reconcile();
        verify(service).reconcile();
    }

    @Test
    void doesNotHideDatabaseFailures() {
        doThrow(new IllegalStateException("database unavailable")).when(service).reconcile();
        assertThrows(IllegalStateException.class, reconciler::reconcile);
    }
}
