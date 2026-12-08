package com.awesomepizza.controller;

import com.awesomepizza.consumer.KitchenQueueNotificationConsumer;
import com.awesomepizza.event.OrderCreatedEvent;
import com.awesomepizza.repository.KitchenQueueRepository;
import com.awesomepizza.service.ClaimNextOrderService;
import com.awesomepizza.service.OrderReceptionService;
import com.awesomepizza.service.KitchenQueueRefreshService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql("/kitchen-test-cleanup.sql")
class KitchenQueueStreamTest {
    @Autowired MockMvc mvc;
    @Autowired OrderReceptionService reception;
    @Autowired ClaimNextOrderService claim;
    @Autowired KitchenQueueNotificationConsumer notifications;
    @Autowired KitchenQueueRefreshService refresh;
    @MockitoSpyBean KitchenQueueRepository queueRepository;

    @Test
    void streamsInitialQueueChangesAndSnapshotAfterReconnect() throws Exception {
        var first = mvc.perform(get("/api/v1/pizzaiolo/orders/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk()).andExpect(request().asyncStarted()).andReturn();
        var second = mvc.perform(get("/api/v1/pizzaiolo/orders/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk()).andReturn();
        assertTrue(first.getResponse().getContentAsString().contains("data:[]"));
        var id = UUID.randomUUID().toString();
        reception.receive(UUID.randomUUID(), new OrderCreatedEvent(id, Instant.now(), List.of(
                new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Pomodoro", "Mozzarella")),
                new OrderCreatedEvent.PizzaSnapshot("Marinara", 1, List.of("Aglio")))));
        notifications.receive(id, "ORDER_CONFIRMED");
        notifications.receive(id, "ORDER_CONFIRMED");
        for (var result : List.of(first, second)) {
            String body = result.getResponse().getContentAsString();
            assertEquals(1, body.split(id, -1).length - 1);
            assertTrue(body.contains("\"ingredients\":[\"Pomodoro\",\"Mozzarella\"]"));
            assertTrue(body.contains("\"name\":\"Marinara\""));
        }
        claim.claimNext();
        notifications.receive(id, "ORDER_CLAIMED");
        assertEquals(2, first.getResponse().getContentAsString().split("data:\\[\\]", -1).length - 1);
        var reconnect = mvc.perform(get("/api/v1/pizzaiolo/orders/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk()).andReturn();
        assertTrue(reconnect.getResponse().getContentAsString().contains("data:[]"));
        assertFalse(reconnect.getResponse().getContentAsString().contains(id));
    }

    @Test
    void reconciliationRecoversMissedNotification() throws Exception {
        var response = mvc.perform(get("/api/v1/pizzaiolo/orders/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk()).andReturn();
        var id = UUID.randomUUID().toString();
        reception.receive(UUID.randomUUID(), new OrderCreatedEvent(id, Instant.now(), List.of(
                new OrderCreatedEvent.PizzaSnapshot("Margherita", 1, List.of("Mozzarella")))));
        assertFalse(response.getResponse().getContentAsString().contains(id));
        refresh.refresh();
        assertTrue(response.getResponse().getContentAsString().contains(id));
    }

    @Test
    void notificationDuringInitialReadIsNotLost() throws Exception {
        var read = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var firstRead = new AtomicBoolean(true);
        doAnswer(invocation -> {
            var result = invocation.callRealMethod();
            if (firstRead.compareAndSet(true, false)) {
                read.countDown();
                assertTrue(release.await(10, TimeUnit.SECONDS));
            }
            return result;
        }).when(queueRepository).findWaitingOrders();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var stream = executor.submit(() -> mvc.perform(get("/api/v1/pizzaiolo/orders/stream")
                    .accept(MediaType.TEXT_EVENT_STREAM)).andReturn());
            try {
                assertTrue(read.await(10, TimeUnit.SECONDS));
                var id = UUID.randomUUID().toString();
                reception.receive(UUID.randomUUID(), new OrderCreatedEvent(id, Instant.now(), List.of(
                        new OrderCreatedEvent.PizzaSnapshot("Margherita", 1, List.of("Mozzarella")))));
                var notification = executor.submit(() -> notifications.receive(id, "ORDER_CONFIRMED"));
                release.countDown();
                var result = stream.get(10, TimeUnit.SECONDS);
                notification.get(10, TimeUnit.SECONDS);
                String body = result.getResponse().getContentAsString();
                assertTrue(body.contains("data:[]"));
                assertTrue(body.contains(id));
            } finally {
                release.countDown();
            }
        }
    }
}
