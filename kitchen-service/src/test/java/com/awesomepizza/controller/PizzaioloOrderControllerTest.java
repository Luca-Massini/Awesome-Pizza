package com.awesomepizza.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "kitchen.kafka.orders-consumer-enabled=false",
        "spring.flyway.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:kitchen-skeleton",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver"
})
@AutoConfigureMockMvc
class PizzaioloOrderControllerTest {
    @Autowired MockMvc mvc;

    @Test
    void queueClaimAndCompletionAreStubs() throws Exception {
        mvc.perform(get("/api/v1/pizzaiolo/orders"))
                .andExpect(status().isNotImplemented()).andExpect(jsonPath("$.code").value("NOT_IMPLEMENTED"));
        mvc.perform(post("/api/v1/pizzaiolo/orders/claim-next")).andExpect(status().isNotImplemented());
        mvc.perform(post("/api/v1/pizzaiolo/orders/order-1/complete")).andExpect(status().isNotImplemented());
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
