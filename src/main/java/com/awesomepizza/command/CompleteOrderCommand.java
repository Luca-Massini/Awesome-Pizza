package com.awesomepizza.command;

import com.awesomepizza.dto.PizzaioloOrderResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;

@Component
public class CompleteOrderCommand
        extends AbstractCommand<String, PizzaioloOrderResponse> {

    @Override
    protected CommandValidationOutcome validate(String input) {
        return CommandValidationOutcome.failure(
                new CommandError("NOT_IMPLEMENTED", "Not implemented yet"));
    }

    @Override
    protected PizzaioloOrderResponse executeInternal(String input) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
