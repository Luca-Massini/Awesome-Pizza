package com.awesomepizza.command;

import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.OrderAcceptedResponse;
import com.awesomepizza.service.OrderCreationService;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CreateOrderCommand extends AbstractCommand<CreateOrderRequest, OrderAcceptedResponse> {
    private final Validator validator;
    private final OrderCreationService orderCreationService;

    @Override
    protected CommandValidationOutcome validate(CreateOrderRequest input) {
        if (input == null || !validator.validate(input).isEmpty()) {
            return CommandValidationOutcome.failure(
                    new CommandError("INVALID_ORDER", "Order items, pizza names and positive quantities are required"));
        }
        return CommandValidationOutcome.success();
    }

    @Override
    protected OrderAcceptedResponse executeInternal(CreateOrderRequest input) {
        return orderCreationService.create(input);
    }
}
