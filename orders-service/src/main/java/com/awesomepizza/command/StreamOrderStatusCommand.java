package com.awesomepizza.command;

import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import com.awesomepizza.service.StreamOrderStatusService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
@RequiredArgsConstructor
public class StreamOrderStatusCommand
        extends AbstractCommand<String, SseEmitter> {
    private final StreamOrderStatusService service;

    @Override
    protected CommandValidationOutcome validate(String input) {
        if (input == null || input.isBlank()) {
            return CommandValidationOutcome.failure(new CommandError("INVALID_ORDER_ID", "Order ID is required"));
        }
        return CommandValidationOutcome.success();
    }

    @Override
    protected SseEmitter executeInternal(String input) {
        return service.stream(input);
    }
}
