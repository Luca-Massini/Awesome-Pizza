package com.awesomepizza.command;

import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class StreamPizzaioloOrdersCommand
        extends AbstractCommand<Void, SseEmitter> {

    @Override
    protected CommandValidationOutcome validate(Void input) {
        return CommandValidationOutcome.failure(
                new CommandError("NOT_IMPLEMENTED", "Not implemented yet"));
    }

    @Override
    protected SseEmitter executeInternal(Void input) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
