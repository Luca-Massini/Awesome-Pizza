package com.awesomepizza.command.architecture;

public record CommandError(
        String code,
        String message
) {
}
