package com.awesomepizza.command;

import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;

@Component
public class GetOrderStatusCommand
        extends AbstractCommand<String, OrderStatusResponse> {

    @Override
    protected CommandValidationOutcome validate(String input) {
        return CommandValidationOutcome.failure(
                new CommandError("NOT_IMPLEMENTED", "Not implemented yet"));
    }

    @Override
    protected OrderStatusResponse executeInternal(String input) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
