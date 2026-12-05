package com.awesomepizza.controller;

import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.service.InvalidOrderException;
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
}
