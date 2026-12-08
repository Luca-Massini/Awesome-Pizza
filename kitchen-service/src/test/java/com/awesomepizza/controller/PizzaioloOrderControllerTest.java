package com.awesomepizza.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import com.awesomepizza.service.OrderReceptionService;
import com.awesomepizza.event.OrderCreatedEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Sql("/kitchen-test-cleanup.sql")
@AutoConfigureMockMvc
class PizzaioloOrderControllerTest {
    @Autowired MockMvc mvc;
    @Autowired OrderReceptionService reception;
    @Autowired JdbcTemplate jdbc;

    @Test
    void queueClaimAndCompletionWorkTogether() throws Exception {
        var id = UUID.randomUUID().toString();
        reception.receive(UUID.randomUUID(), new OrderCreatedEvent(id, Instant.now(),
                List.of(new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Mozzarella")))));
        mvc.perform(get("/api/v1/pizzaiolo/orders"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].orderId").value(id))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$[0].pizzas[0].name").value("Margherita"))
                .andExpect(jsonPath("$[0].pizzas[0].quantity").value(2))
                .andExpect(jsonPath("$[0].pizzas[0].ingredients[0]").value("Mozzarella"));
        mvc.perform(post("/api/v1/pizzaiolo/orders/claim-next"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PREPARATION"))
                .andExpect(jsonPath("$.pizzas[0].quantity").value(2))
                .andExpect(jsonPath("$.pizzas[0].ingredients[0]").value("Mozzarella"));
        mvc.perform(post("/api/v1/pizzaiolo/orders/claim-next"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ORDER_ALREADY_IN_PREPARATION"));
        mvc.perform(get("/api/v1/pizzaiolo/orders"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(post("/api/v1/pizzaiolo/orders/" + id + "/complete"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.pizzas").doesNotExist());
        mvc.perform(post("/api/v1/pizzaiolo/orders/" + id + "/complete"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void queueReturnsEachOrdersPizzasAndIngredientsInConfirmationOrder() throws Exception {
        var firstId = "00000000-0000-0000-0000-000000000001";
        var secondId = "00000000-0000-0000-0000-000000000002";
        reception.receive(UUID.randomUUID(), new OrderCreatedEvent(firstId, Instant.now(), List.of(
                new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Pomodoro", "Mozzarella")),
                new OrderCreatedEvent.PizzaSnapshot("Marinara", 1, List.of("Aglio")))));
        reception.receive(UUID.randomUUID(), new OrderCreatedEvent(secondId, Instant.now(), List.of(
                new OrderCreatedEvent.PizzaSnapshot("Bianca", 3, List.of()))));
        jdbc.update("update kitchen_orders set confirmed_at = ?", java.sql.Timestamp.from(Instant.EPOCH));

        mvc.perform(get("/api/v1/pizzaiolo/orders"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [
                          {"orderId":"00000000-0000-0000-0000-000000000001","status":"CONFIRMED",
                           "pizzas":[
                             {"name":"Margherita","quantity":2,"ingredients":["Pomodoro","Mozzarella"]},
                             {"name":"Marinara","quantity":1,"ingredients":["Aglio"]}
                           ]},
                          {"orderId":"00000000-0000-0000-0000-000000000002","status":"CONFIRMED",
                           "pizzas":[{"name":"Bianca","quantity":3,"ingredients":[]}]}
                        ]
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void emptyQueueAndMissingOrUnclaimedOrderHaveExplicitResponses() throws Exception {
        mvc.perform(get("/api/v1/pizzaiolo/orders"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(post("/api/v1/pizzaiolo/orders/claim-next"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(post("/api/v1/pizzaiolo/orders/missing/complete"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        var id = UUID.randomUUID().toString();
        reception.receive(UUID.randomUUID(), new OrderCreatedEvent(id, Instant.now(),
                List.of(new OrderCreatedEvent.PizzaSnapshot("Margherita", 1, List.of()))));
        mvc.perform(post("/api/v1/pizzaiolo/orders/" + id + "/complete"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ORDER_NOT_IN_PREPARATION"));
    }

    @Test
    void streamReturnsInitialEmptyQueue() throws Exception {
        mvc.perform(get("/api/v1/pizzaiolo/orders/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("event:queue")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data:[]")));
    }

    @Test
    void onlyKitchenEndpointsAreExposed() throws Exception {
        mvc.perform(get("/api/v1/orders/order-1")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
