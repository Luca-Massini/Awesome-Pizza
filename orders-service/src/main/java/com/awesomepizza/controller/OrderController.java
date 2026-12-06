package com.awesomepizza.controller;

import com.awesomepizza.command.CreateOrderCommand;
import com.awesomepizza.command.GetOrderStatusCommand;
import com.awesomepizza.command.StreamOrderStatusCommand;
import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandResult;
import com.awesomepizza.dto.CreateOrderRequest;
import com.awesomepizza.dto.CreateOrderOperation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final CreateOrderCommand createOrderCommand;
    private final GetOrderStatusCommand getOrderStatusCommand;
    private final StreamOrderStatusCommand streamOrderStatusCommand;


    @PostMapping
    public ResponseEntity<?> createOrder(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        return toResponse(createOrderCommand.execute(new CreateOrderOperation(idempotencyKey, request)), HttpStatus.ACCEPTED);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<?> getOrderStatus(
            @PathVariable String orderId) {
        return toResponse(getOrderStatusCommand.execute(orderId), HttpStatus.OK);
    }

    @GetMapping(value = "/{orderId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> streamOrderStatus(@PathVariable String orderId) {
        return StreamResponseHandler.toResponse(streamOrderStatusCommand.execute(orderId));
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
