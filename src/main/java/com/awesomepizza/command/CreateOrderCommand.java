package com.awesomepizza.command;

import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.OrderAcceptedResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;

@Component
public class CreateOrderCommand
        extends AbstractCommand<CreateOrderRequest, OrderAcceptedResponse> {

    @Override
    protected CommandValidationOutcome validate(CreateOrderRequest input) {
        return CommandValidationOutcome.failure(
                new CommandError("NOT_IMPLEMENTED", "Not implemented yet"));
    }

    @Override
    protected OrderAcceptedResponse executeInternal(CreateOrderRequest input) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
