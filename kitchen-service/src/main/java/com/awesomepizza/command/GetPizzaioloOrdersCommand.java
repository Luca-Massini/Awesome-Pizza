package com.awesomepizza.command;

import com.awesomepizza.dto.PizzaioloOrderResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;
import com.awesomepizza.service.GetKitchenQueueService;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GetPizzaioloOrdersCommand
        extends AbstractCommand<Void, List<PizzaioloOrderResponse>> {
    private final GetKitchenQueueService service;

    @Override
    protected CommandValidationOutcome validate(Void input) {
        return CommandValidationOutcome.success();
    }

    @Override
    protected List<PizzaioloOrderResponse> executeInternal(Void input) {
        return service.getOrders();
    }
}
