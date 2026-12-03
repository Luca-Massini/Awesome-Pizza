package com.awesomepizza.command;

import com.awesomepizza.dto.ClaimedOrderResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;

@Component
public class ClaimNextOrderCommand
        extends AbstractCommand<Void, ClaimedOrderResponse> {

    @Override
    protected CommandValidationOutcome validate(Void input) {
        return CommandValidationOutcome.failure(
                new CommandError("NOT_IMPLEMENTED", "Not implemented yet"));
    }

    @Override
    protected ClaimedOrderResponse executeInternal(Void input) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
