package com.awesomepizza.command.architecture;

public abstract class AbstractCommand<I, O> {

    public final boolean canExecute(I input) {
        return validate(input).successful();
    }

    public final CommandResult<O> execute(I input) {
        CommandValidationOutcome outcome = validate(input);
        if (!outcome.successful()) {
            return CommandResult.failure(outcome.error());
        }

        return CommandResult.success(executeInternal(input));
    }

    protected abstract CommandValidationOutcome validate(I input);

    protected abstract O executeInternal(I input);
}
