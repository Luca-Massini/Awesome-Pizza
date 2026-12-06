package com.awesomepizza.controller;

import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.service.KitchenOrderException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class KitchenErrorHandler {
    @ExceptionHandler(KitchenOrderException.class)
    public ResponseEntity<CommandError> handleOrderError(KitchenOrderException exception) {
        HttpStatus status = exception.reason() == KitchenOrderException.Reason.ORDER_NOT_FOUND
                ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
        return ResponseEntity.status(status)
                .body(new CommandError(exception.reason().name(), exception.getMessage()));
    }
}
