package com.awesomepizza.command.architecture;

public final class CommandValidationOutcome {

    private final boolean successful;
    private final CommandError error;

    private CommandValidationOutcome(boolean successful, CommandError error) {
        this.successful = successful;
        this.error = error;
    }

    public static CommandValidationOutcome success() {
        return new CommandValidationOutcome(true, null);
    }

    public static CommandValidationOutcome failure(CommandError error) {
        return new CommandValidationOutcome(false, error);
    }

    boolean successful() {
        return successful;
    }

    CommandError error() {
        return error;
    }
}
