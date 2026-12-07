package com.awesomepizza.controller;

import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.service.InvalidOrderException;
import com.awesomepizza.service.OrderNotFoundException;
import com.awesomepizza.service.IdempotencyConflictException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class OrderErrorHandler {
    @ExceptionHandler(InvalidOrderException.class)
    public ResponseEntity<CommandError> handleInvalidOrder(InvalidOrderException exception) {
        return ResponseEntity.badRequest()
                .body(new CommandError(exception.reason().name(), exception.getMessage()));
    }

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<CommandError> handleOrderNotFound(OrderNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                .body(new CommandError("ORDER_NOT_FOUND", exception.getMessage()));
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<CommandError> handleIdempotencyConflict(IdempotencyConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new CommandError("IDEMPOTENCY_KEY_CONFLICT", exception.getMessage()));
    }
}
