package com.awesomepizza.command;

import com.awesomepizza.dto.OrderStatusResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import com.awesomepizza.service.GetOrderStatusService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GetOrderStatusCommand
        extends AbstractCommand<String, OrderStatusResponse> {
    private final GetOrderStatusService service;

    @Override
    protected CommandValidationOutcome validate(String input) {
        if (input == null || input.isBlank()) {
            return CommandValidationOutcome.failure(new CommandError("INVALID_ORDER_ID", "Order ID is required"));
        }
        return CommandValidationOutcome.success();
    }

    @Override
    protected OrderStatusResponse executeInternal(String input) {
        return service.getStatus(input);
    }
}
