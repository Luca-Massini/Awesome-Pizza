package com.awesomepizza.command;

import com.awesomepizza.dto.PizzaioloOrderResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class GetPizzaioloOrdersCommand
        extends AbstractCommand<Void, List<PizzaioloOrderResponse>> {

    @Override
    protected CommandValidationOutcome validate(Void input) {
        return CommandValidationOutcome.failure(
                new CommandError("NOT_IMPLEMENTED", "Not implemented yet"));
    }

    @Override
    protected List<PizzaioloOrderResponse> executeInternal(Void input) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
