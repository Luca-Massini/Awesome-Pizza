package com.awesomepizza.command;

import com.awesomepizza.dto.ClaimedOrderResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;
import com.awesomepizza.service.ClaimNextOrderService;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ClaimNextOrderCommand
        extends AbstractCommand<Void, ClaimedOrderResponse> {
    private final ClaimNextOrderService service;

    @Override
    protected CommandValidationOutcome validate(Void input) {
        return CommandValidationOutcome.success();
    }

    @Override
    protected ClaimedOrderResponse executeInternal(Void input) {
        return service.claimNext();
    }
}
