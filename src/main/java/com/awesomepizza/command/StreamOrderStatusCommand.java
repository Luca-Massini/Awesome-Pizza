package com.awesomepizza.command;

import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class StreamOrderStatusCommand
        extends AbstractCommand<String, SseEmitter> {

    @Override
    protected CommandValidationOutcome validate(String input) {
        return CommandValidationOutcome.failure(
                new CommandError("NOT_IMPLEMENTED", "Not implemented yet"));
    }

    @Override
    protected SseEmitter executeInternal(String input) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
