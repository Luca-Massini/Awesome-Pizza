package com.awesomepizza.controller;

import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandResult;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StreamResponseHandlerTest {
    @Test
    void successReturnsOriginalEmitter() {
        var emitter = new SseEmitter();
        var response = StreamResponseHandler.toResponse(CommandResult.success(emitter));
        assertEquals(200, response.getStatusCode().value());
        assertSame(emitter, response.getBody());
    }

    @Test
    void failuresProduceJsonWithAppropriateStatus() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new StreamResponseHandler()).build();
        mvc.perform(get("/test-stream/NOT_IMPLEMENTED"))
                .andExpect(status().isNotImplemented())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("NOT_IMPLEMENTED"))
                .andExpect(jsonPath("$.message").value("failure"));
        mvc.perform(get("/test-stream/INVALID"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("INVALID"));
    }

    @RestController
    static class TestController {
        @GetMapping("/test-stream/{code}")
        public Object failure(@PathVariable String code) {
            return StreamResponseHandler.toResponse(CommandResult.failure(new CommandError(code, "failure")));
        }
    }
}
