package com.awesomepizza.controller;

import com.awesomepizza.consumer.KitchenOrderConsumer;
import com.awesomepizza.consumer.OrderStatusNotificationConsumer;
import com.awesomepizza.repository.OrderStatusRepository;
import com.awesomepizza.service.OrderStatusRefreshService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql("/order-test-data.sql")
class OrderStatusStreamTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired KitchenOrderConsumer consumer;
    @Autowired TransactionTemplate transaction;
    @Autowired OrderStatusNotificationConsumer notifications;
    @Autowired OrderStatusRefreshService refresh;
    @MockitoSpyBean OrderStatusRepository statusRepository;

    @Test
    void streamsInitialStatusAndCommittedKitchenTransitionsToInterestedClients() throws Exception {
        String id = createOrder();
        String other = createOrder();
        var first = mvc.perform(get("/api/v1/orders/{id}/stream", id).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk()).andExpect(request().asyncStarted())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)).andReturn();
        var second = mvc.perform(get("/api/v1/orders/{id}/stream", id)).andReturn();
        var unrelated = mvc.perform(get("/api/v1/orders/{id}/stream", other)).andReturn();
        assertTrue(first.getResponse().getContentAsString().contains("\"status\":\"PENDING_CONFIRMATION\""));

        String confirmed = UUID.randomUUID().toString();
        receive(id, confirmed, "ORDER_CONFIRMED", "CONFIRMED");
        assertFalse(first.getResponse().getContentAsString().contains("\"status\":\"CONFIRMED\""));
        notifications.receive(id, "ORDER_STATUS_UPDATED");
        receive(id, confirmed, "ORDER_CONFIRMED", "CONFIRMED");
        notifications.receive(id, "ORDER_STATUS_UPDATED");
        receive(id, UUID.randomUUID().toString(), "ORDER_CLAIMED", "IN_PREPARATION");
        notifications.receive(id, "ORDER_STATUS_UPDATED");
        receive(id, UUID.randomUUID().toString(), "ORDER_COMPLETED", "COMPLETED");
        notifications.receive(id, "ORDER_STATUS_UPDATED");
        for (var result : new org.springframework.test.web.servlet.MvcResult[] {first, second}) {
            String body = result.getResponse().getContentAsString();
            assertTrue(body.contains("event:order-status"));
            assertEquals(1, body.split("\"status\":\"CONFIRMED\"", -1).length - 1);
            assertTrue(body.contains("\"status\":\"IN_PREPARATION\""));
            assertTrue(body.contains("\"status\":\"COMPLETED\""));
        }
        assertFalse(unrelated.getResponse().getContentAsString().contains("CONFIRMED"));
        var reconnect = mvc.perform(get("/api/v1/orders/{id}/stream", id)).andReturn();
        assertTrue(reconnect.getResponse().getContentAsString().contains("\"status\":\"COMPLETED\""));
    }

    @Test
    void rollbackDoesNotSendAnUpdate() throws Exception {
        String id = createOrder();
        var result = mvc.perform(get("/api/v1/orders/{id}/stream", id)).andReturn();
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            receive(id, UUID.randomUUID().toString(), "ORDER_CONFIRMED", "CONFIRMED");
            throw new IllegalStateException("rollback");
        }));
        assertFalse(result.getResponse().getContentAsString().contains("\"status\":\"CONFIRMED\""));
        assertEquals("PENDING_CONFIRMATION", jdbc.queryForObject("select status from active_orders where id=?", String.class, id));
        assertEquals(0, jdbc.queryForObject("select count(*) from outbox where order_id=? and event_type='ORDER_STATUS_UPDATED'", Integer.class, id));
    }

    @Test
    void notificationRefreshesAnOpenStreamFromTheSharedDatabase() throws Exception {
        String id = createOrder();
        var result = mvc.perform(get("/api/v1/orders/{id}/stream", id)).andReturn();
        jdbc.update("update active_orders set status='CONFIRMED' where id=?", id);

        notifications.receive(id, "ORDER_STATUS_UPDATED");
        notifications.receive(id, "ORDER_STATUS_UPDATED");

        String body = result.getResponse().getContentAsString();
        assertEquals(1, body.split("\"status\":\"CONFIRMED\"", -1).length - 1);
    }

    @Test
    void reconciliationRecoversAnUpdateWithoutANotification() throws Exception {
        String id = createOrder();
        var result = mvc.perform(get("/api/v1/orders/{id}/stream", id)).andReturn();
        jdbc.update("update active_orders set status='COMPLETED' where id=?", id);

        refresh.reconcile();

        assertTrue(result.getResponse().getContentAsString().contains("\"status\":\"COMPLETED\""));
    }

    @Test
    void delayedNotificationCannotRegressStream() throws Exception {
        String id = createOrder();
        jdbc.update("update active_orders set status='COMPLETED' where id=?", id);
        var result = mvc.perform(get("/api/v1/orders/{id}/stream", id)).andReturn();
        notifications.receive(id, "ORDER_STATUS_UPDATED");
        String body = result.getResponse().getContentAsString();
        assertTrue(body.contains("\"status\":\"COMPLETED\""));
        assertFalse(body.contains("\"status\":\"CONFIRMED\""));
    }

    @Test
    void statusChangeDuringInitialReadIsNotLost() throws Exception {
        String id = createOrder();
        var read = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        doAnswer(invocation -> {
            var order = invocation.callRealMethod();
            read.countDown();
            assertTrue(release.await(10, TimeUnit.SECONDS));
            return order;
        }).when(statusRepository).findById(id);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var stream = executor.submit(() -> mvc.perform(get("/api/v1/orders/{id}/stream", id)).andReturn());
            try {
                assertTrue(read.await(10, TimeUnit.SECONDS));
                var update = executor.submit(() -> {
                    receive(id, UUID.randomUUID().toString(), "ORDER_CONFIRMED", "CONFIRMED");
                    notifications.receive(id, "ORDER_STATUS_UPDATED");
                    return null;
                });
                for (int i = 0; i < 100; i++) {
                    if ("CONFIRMED".equals(jdbc.queryForObject("select status from active_orders where id=?", String.class, id))) {
                        break;
                    }
                    Thread.sleep(25);
                }
                assertEquals("CONFIRMED", jdbc.queryForObject("select status from active_orders where id=?", String.class, id));
                release.countDown();
                var result = stream.get(10, TimeUnit.SECONDS);
                update.get(10, TimeUnit.SECONDS);
                String body = result.getResponse().getContentAsString();
                assertTrue(body.contains("\"status\":\"PENDING_CONFIRMATION\""));
                assertTrue(body.contains("\"status\":\"CONFIRMED\""));
            } finally {
                release.countDown();
            }
        }
    }

    private String createOrder() {
        String id = UUID.randomUUID().toString();
        jdbc.update("insert into active_orders (id, status, created_at, version) values (?, 'PENDING_CONFIRMATION', current_timestamp, 0)", id);
        return id;
    }

    private void receive(String id, String eventId, String type, String status) {
        String payload = "{\"orderId\":\"" + id + "\",\"status\":\"" + status
                + "\",\"occurredAt\":\"2026-01-01T12:00:00Z\"}";
        consumer.receive(id, eventId, type, payload);
    }
}
