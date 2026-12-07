package com.awesomepizza.command;

import com.awesomepizza.dto.KitchenQueueOrderResponse;
import com.awesomepizza.command.architecture.AbstractCommand;
import com.awesomepizza.command.architecture.CommandValidationOutcome;
import org.springframework.stereotype.Component;
import com.awesomepizza.service.GetKitchenQueueService;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GetPizzaioloOrdersCommand
        extends AbstractCommand<Void, List<KitchenQueueOrderResponse>> {
    private final GetKitchenQueueService service;

    @Override
    protected CommandValidationOutcome validate(Void input) {
        return CommandValidationOutcome.success();
    }

    @Override
    protected List<KitchenQueueOrderResponse> executeInternal(Void input) {
        return service.getOrders();
    }
}
