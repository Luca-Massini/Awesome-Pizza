package com.awesomepizza.controller;

import com.awesomepizza.command.ClaimNextOrderCommand;
import com.awesomepizza.command.CompleteOrderCommand;
import com.awesomepizza.command.GetPizzaioloOrdersCommand;
import com.awesomepizza.command.StreamPizzaioloOrdersCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandResult;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/pizzaiolo/orders")
public class PizzaioloOrderController {

    private final GetPizzaioloOrdersCommand getPizzaioloOrdersCommand;
    private final ClaimNextOrderCommand claimNextOrderCommand;
    private final CompleteOrderCommand completeOrderCommand;
    private final StreamPizzaioloOrdersCommand streamPizzaioloOrdersCommand;

    @GetMapping
    public ResponseEntity<?> getOrders() {
        return toResponse(getPizzaioloOrdersCommand.execute(null), HttpStatus.OK);
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> streamOrders() {
        return StreamResponseHandler.toResponse(streamPizzaioloOrdersCommand.execute(null));
    }

    @PostMapping("/claim-next")
    public ResponseEntity<?> claimNextOrder() {
        var result = claimNextOrderCommand.execute(null);
        if (result.isSuccess() && result.data() == null) {
            return ResponseEntity.noContent().build();
        }
        return toResponse(result, HttpStatus.OK);
    }

    @PostMapping("/{orderId}/complete")
    public ResponseEntity<?> completeOrder(
            @PathVariable String orderId) {
        return toResponse(completeOrderCommand.execute(orderId), HttpStatus.OK);
    }

    private <T> ResponseEntity<?> toResponse(
            CommandResult<T> result,
            HttpStatus successStatus) {
        if (!result.isSuccess()) {
            return ResponseEntity.status(errorStatus(result.error())).body(result.error());
        }
        return ResponseEntity.status(successStatus).body(result.data());
    }

    private HttpStatus errorStatus(CommandError error) {
        return switch (error.code()) {
            case "NOT_IMPLEMENTED" -> HttpStatus.NOT_IMPLEMENTED;
            default -> HttpStatus.BAD_REQUEST;
        };
    }
}
