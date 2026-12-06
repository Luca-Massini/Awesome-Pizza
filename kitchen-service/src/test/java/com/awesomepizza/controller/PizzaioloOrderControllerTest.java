package com.awesomepizza.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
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

    @Test
    void queueClaimAndCompletionWorkTogether() throws Exception {
        var id = UUID.randomUUID().toString();
        reception.receive(UUID.randomUUID(), new OrderCreatedEvent(id, Instant.now(),
                List.of(new OrderCreatedEvent.PizzaSnapshot("Margherita", 2, List.of("Mozzarella")))));
        mvc.perform(get("/api/v1/pizzaiolo/orders"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].orderId").value(id));
        mvc.perform(post("/api/v1/pizzaiolo/orders/claim-next"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PREPARATION"))
                .andExpect(jsonPath("$.pizzas[0].quantity").value(2))
                .andExpect(jsonPath("$.pizzas[0].ingredients[0]").value("Mozzarella"));
        mvc.perform(post("/api/v1/pizzaiolo/orders/claim-next"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ORDER_ALREADY_IN_PREPARATION"));
        mvc.perform(get("/api/v1/pizzaiolo/orders"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(post("/api/v1/pizzaiolo/orders/" + id + "/complete"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(post("/api/v1/pizzaiolo/orders/" + id + "/complete"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void emptyQueueAndMissingOrUnclaimedOrderHaveExplicitResponses() throws Exception {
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
    void streamReturnsJsonNotImplementedError() throws Exception {
        mvc.perform(get("/api/v1/pizzaiolo/orders/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isNotImplemented())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("NOT_IMPLEMENTED"));
    }

    @Test
    void onlyKitchenEndpointsAreExposed() throws Exception {
        mvc.perform(get("/api/v1/orders/order-1")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
