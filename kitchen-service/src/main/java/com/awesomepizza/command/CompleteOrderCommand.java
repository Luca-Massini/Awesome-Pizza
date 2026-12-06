package com.awesomepizza.command;

import com.awesomepizza.dto.PizzaioloOrderResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;
import com.awesomepizza.service.CompleteOrderService;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CompleteOrderCommand
        extends AbstractCommand<String, PizzaioloOrderResponse> {
    private final CompleteOrderService service;

    @Override
    protected CommandValidationOutcome validate(String input) {
        if (input == null || input.isBlank()) {
            return CommandValidationOutcome.failure(new CommandError("INVALID_ORDER_ID", "Order ID is required"));
        }
        return CommandValidationOutcome.success();
    }

    @Override
    protected PizzaioloOrderResponse executeInternal(String input) {
        return service.complete(input);
    }
}
