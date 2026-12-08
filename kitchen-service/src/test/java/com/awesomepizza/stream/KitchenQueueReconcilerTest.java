package com.awesomepizza.stream;

import com.awesomepizza.service.KitchenQueueRefreshService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class KitchenQueueReconcilerTest {
    @Test
    void delegatesToRefresh() {
        var service = mock(KitchenQueueRefreshService.class);
        new KitchenQueueReconciler(service).reconcile();
        verify(service).refresh();
    }

    @Test
    void propagatesFailureAndSchedulerRemainsConfigured() throws Exception {
        var service = mock(KitchenQueueRefreshService.class);
        var failure = new IllegalStateException("database unavailable");
        doThrow(failure).when(service).refresh();
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> new KitchenQueueReconciler(service).reconcile()));
        var scheduled = KitchenQueueReconciler.class.getMethod("reconcile").getAnnotation(Scheduled.class);
        assertEquals("${kitchen.stream.reconciliation-interval-ms:60000}", scheduled.fixedDelayString());
        assertEquals(scheduled.fixedDelayString(), scheduled.initialDelayString());
        var condition = KitchenQueueReconciler.class.getAnnotation(ConditionalOnProperty.class);
        assertArrayEquals(new String[]{"kitchen.stream.reconciliation-enabled"}, condition.name());
        assertTrue(condition.matchIfMissing());
    }
}
