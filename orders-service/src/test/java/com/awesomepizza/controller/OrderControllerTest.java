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
        "spring.flyway.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:orders-skeleton",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver"
})
@AutoConfigureMockMvc
class OrderControllerTest {
    @Autowired MockMvc mvc;

    @Test
    void validCreationReturnsNotImplemented() throws Exception {
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":2}]}"))
                .andExpect(status().isNotImplemented())
                .andExpect(jsonPath("$.code").value("NOT_IMPLEMENTED"));
    }

    @Test
    void invalidCreationIsRejectedByValidation() throws Exception {
        for (String payload : new String[] {
                "{\"items\":[]}", "{\"items\":null}", "{\"items\":[null]}",
                "{\"items\":[{\"pizza\":\"\",\"quantity\":1}]}",
                "{\"items\":[{\"pizza\":\"Margherita\",\"quantity\":0}]}"}) {
            mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void statusAndStreamAreStubs() throws Exception {
        mvc.perform(get("/api/v1/orders/order-1")).andExpect(status().isNotImplemented());
        mvc.perform(get("/api/v1/orders/order-1/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isNotImplemented())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("NOT_IMPLEMENTED"));
    }

    @Test
    void onlyCustomerEndpointsAreExposed() throws Exception {
        mvc.perform(get("/api/v1/pizzaiolo/orders")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
