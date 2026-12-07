package com.awesomepizza.controller;

import com.awesomepizza.entity.Pizzas;
import com.awesomepizza.dto.OrderStatus;
import com.awesomepizza.event.KitchenOrderEvent;
import com.awesomepizza.repository.OrderCreationRepository;
import com.awesomepizza.service.KitchenEventReceptionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql("/order-test-data.sql")
class OrderControllerTest {
    @Autowired MockMvc mvc;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;
    @Autowired KitchenEventReceptionService receptionService;
    @MockitoSpyBean OrderCreationRepository repository;

    @BeforeEach
    void mockPostgresLocksButKeepRealH2Persistence() {
        doAnswer(invocation -> entityManager.createQuery(
                        "select p from Pizzas p where p.name in :names", Pizzas.class)
                .setParameter("names", invocation.getArgument(0)).getResultList())
                .when(repository).findPizzasForCreation(anyCollection());
    }

    @Test
    void validCreationReturnsAcceptedOnlyAfterOrderAndOutboxCommit() throws Exception {
        var result = mvc.perform(post("/api/v1/orders").header("Idempotency-Key", UUID.randomUUID().toString()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":2}]}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING_CONFIRMATION"))
                .andExpect(jsonPath("$.orderId").isString()).andReturn();
        var orderId = objectMapper.readTree(result.getResponse().getContentAsString()).get("orderId").asText();
        UUID.fromString(orderId);
        assertEquals(orderId, jdbc.queryForObject("select id from active_orders", String.class));
        assertEquals(orderId, jdbc.queryForObject("select order_id from outbox", String.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from active_order_items", Integer.class));
    }

    @Test
    void creationRequiresValidIdempotencyKey() throws Exception {
        String payload = "{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":1}]}";
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));
        mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "invalid")
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));
        verifyNoInteractions(repository);
    }

    @Test
    void retryReturnsOriginalResponseAndDifferentPayloadConflicts() throws Exception {
        String key = UUID.randomUUID().toString();
        String payload = "{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":1}]}";
        var first = mvc.perform(post("/api/v1/orders").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        var orderId = objectMapper.readTree(first).get("orderId").asText();
        jdbc.update("update active_orders set status='CONFIRMED' where id=?", orderId);
        mvc.perform(post("/api/v1/orders").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isAccepted()).andExpect(content().json(first));
        mvc.perform(post("/api/v1/orders").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":2}]}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));
        assertEquals(1, jdbc.queryForObject("select count(*) from active_orders", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from outbox", Integer.class));
    }

    @Test
    void invalidCreationIsRejectedByValidation() throws Exception {
        for (String payload : new String[] {
                "{\"items\":[]}", "{\"items\":null}", "{\"items\":[null]}",
                "{\"items\":[{\"pizza\":\"\",\"quantity\":1}]}",
                "{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":0}]}",
                "{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":null}]}",
                "{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":-1}]}",
                "{\"items\":[{\"pizza\":\" \",\"quantity\":1}]}",
                "{}"}) {
            mvc.perform(post("/api/v1/orders").header("Idempotency-Key", UUID.randomUUID().toString()).contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(repository);
    }

    @Test
    void unavailablePizzaReturnsBadRequestWithoutWrites() throws Exception {
        for (String pizza : new String[] {"Unknown", "Carbonara"}) {
            String expectedCode = pizza.equals("Unknown") ? "PIZZA_NOT_FOUND" : "PIZZA_NOT_ON_MENU";
            String expectedMessage = pizza.equals("Unknown")
                    ? "Pizza does not exist: Unknown" : "Pizza is not on the menu: Carbonara";
            mvc.perform(post("/api/v1/orders").header("Idempotency-Key", UUID.randomUUID().toString()).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":1},"
                                    + "{\"pizza\":\"" + pizza + "\",\"quantity\":1}]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(expectedCode))
                    .andExpect(jsonPath("$.message").value(expectedMessage));
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from active_orders", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from active_order_items", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from outbox", Integer.class));
    }

    @Test
    void commitFailureNeverProducesAcceptedResponse() {
        doAnswer(invocation -> {
            invocation.callRealMethod();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void beforeCommit(boolean readOnly) {
                    throw new IllegalStateException("Commit failed");
                }
            });
            return null;
        }).when(repository).save(any(), any());
        assertThrows(ServletException.class, () -> mvc.perform(post("/api/v1/orders")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":1}]}")));
        assertEquals(0, jdbc.queryForObject("select count(*) from active_orders", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from outbox", Integer.class));
    }

    @Test
    void statusReturnsCurrentPersistedState() throws Exception {
        String orderId = UUID.randomUUID().toString();
        jdbc.update("insert into active_orders (id, status, created_at, version) values (?, ?, current_timestamp, 0)",
                orderId, "PENDING_CONFIRMATION");
        for (String orderStatus : new String[] {"PENDING_CONFIRMATION", "CONFIRMED", "IN_PREPARATION", "COMPLETED"}) {
            jdbc.update("update active_orders set status = ? where id = ?", orderStatus, orderId);
            mvc.perform(get("/api/v1/orders/{orderId}", orderId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.orderId").value(orderId))
                    .andExpect(jsonPath("$.status").value(orderStatus));
        }
    }

    @Test
    void statusReturnsNotFoundForUnknownOrder() throws Exception {
        String orderId = UUID.randomUUID().toString();
        mvc.perform(get("/api/v1/orders/{orderId}", orderId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Order not found: " + orderId));
    }

    @Test
    void statusReflectsReceivedKitchenEvent() throws Exception {
        String orderId = UUID.randomUUID().toString();
        jdbc.update("insert into active_orders (id, status, created_at, version) values (?, ?, current_timestamp, 0)",
                orderId, "PENDING_CONFIRMATION");
        receptionService.receive(UUID.randomUUID(), new KitchenOrderEvent(orderId, OrderStatus.CONFIRMED, Instant.now()));

        mvc.perform(get("/api/v1/orders/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void streamReturnsNotFoundForMissingOrder() throws Exception {
        mvc.perform(get("/api/v1/orders/order-1/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void onlyCustomerEndpointsAreExposed() throws Exception {
        mvc.perform(get("/api/v1/pizzaiolo/orders")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
