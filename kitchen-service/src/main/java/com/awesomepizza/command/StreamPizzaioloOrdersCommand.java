package com.awesomepizza.command;

import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import com.awesomepizza.service.StreamKitchenQueueService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
@RequiredArgsConstructor
public class StreamPizzaioloOrdersCommand
        extends AbstractCommand<Void, SseEmitter> {
    private final StreamKitchenQueueService service;

    @Override
    protected CommandValidationOutcome validate(Void input) {
        return CommandValidationOutcome.success();
    }

    @Override
    protected SseEmitter executeInternal(Void input) {
        return service.stream();
    }
}
