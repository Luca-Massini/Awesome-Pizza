package com.awesomepizza.command.architecture;

public record CommandResult<O>(
        O data,
        CommandError error
) {

    public boolean isSuccess() {
        return error == null;
    }

    public static <O> CommandResult<O> success(O data) {
        return new CommandResult<>(data, null);
    }

    public static <O> CommandResult<O> failure(CommandError error) {
        return new CommandResult<>(null, error);
    }
}
