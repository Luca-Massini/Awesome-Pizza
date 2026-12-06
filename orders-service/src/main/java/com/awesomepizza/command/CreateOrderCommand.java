package com.awesomepizza.command;

import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.CreateOrderOperation;
import com.awesomepizza.dto.OrderAcceptedResponse;
import com.awesomepizza.service.OrderCreationService;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CreateOrderCommand extends AbstractCommand<CreateOrderOperation, OrderAcceptedResponse> {
    private final Validator validator;
    private final OrderCreationService orderCreationService;

    @Override
    protected CommandValidationOutcome validate(CreateOrderOperation input) {
        if (input == null || !isValidKey(input.idempotencyKey())) {
            return CommandValidationOutcome.failure(
                    new CommandError("INVALID_IDEMPOTENCY_KEY", "A canonical UUID Idempotency-Key is required"));
        }
        CreateOrderRequest request = input.request();
        if (request == null || !validator.validate(request).isEmpty()) {
            return CommandValidationOutcome.failure(
                    new CommandError("INVALID_ORDER", "Order items, pizza names and positive quantities are required"));
        }
        return CommandValidationOutcome.success();
    }

    @Override
    protected OrderAcceptedResponse executeInternal(CreateOrderOperation input) {
        return orderCreationService.create(UUID.fromString(input.idempotencyKey()), input.request());
    }

    private boolean isValidKey(String key) {
        if (key == null) {
            return false;
        }
        try {
            return UUID.fromString(key).toString().equalsIgnoreCase(key);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
