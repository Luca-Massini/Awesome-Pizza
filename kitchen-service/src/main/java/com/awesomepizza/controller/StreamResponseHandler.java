package com.awesomepizza.controller;

import com.awesomepizza.command.architecture.CommandError;
import com.awesomepizza.command.architecture.CommandResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestControllerAdvice
public class StreamResponseHandler {

    public static ResponseEntity<SseEmitter> toResponse(CommandResult<SseEmitter> result) {
        if (!result.isSuccess()) {
            throw new StreamCommandException(result.error());
        }
        return ResponseEntity.ok(result.data());
    }

    @ExceptionHandler(StreamCommandException.class)
    public ResponseEntity<CommandError> handleError(StreamCommandException exception) {
        CommandError error = exception.error;
        HttpStatus status = "NOT_IMPLEMENTED".equals(error.code())
                ? HttpStatus.NOT_IMPLEMENTED : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(error);
    }

    private static class StreamCommandException extends RuntimeException {
        private final CommandError error;

        private StreamCommandException(CommandError error) {
            super(error.message());
            this.error = error;
        }
    }
}
