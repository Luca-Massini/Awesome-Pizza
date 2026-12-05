package com.awesomepizza.command.architecture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AbstractCommandTest {
    private final CommandError error = new CommandError("INVALID_INPUT", "Input is required");

    @Test
    void canExecuteValidatesWithoutExecutingBusinessLogic() {
        var command = new TrackingCommand();

        assertTrue(command.canExecute("pizza"));
        assertFalse(command.canExecute(null));
        assertEquals(2, command.validations);
        assertEquals(0, command.executions);
    }

    @Test
    void executeValidatesOnceThenReturnsBusinessResult() {
        var command = new TrackingCommand();

        var result = command.execute("pizza");

        assertTrue(result.isSuccess());
        assertEquals("PIZZA", result.data());
        assertNull(result.error());
        assertEquals(1, command.validations);
        assertEquals(1, command.executions);
        assertEquals("pizza", command.receivedInput);
    }

    @Test
    void invalidInputPreservesValidationErrorAndDoesNotExecute() {
        var command = new TrackingCommand();

        var result = command.execute(null);

        assertFalse(result.isSuccess());
        assertNull(result.data());
        assertSame(error, result.error());
        assertEquals(1, command.validations);
        assertEquals(0, command.executions);
    }

    @Test
    void executeRevalidatesAfterCanExecute() {
        var command = new TrackingCommand();
        assertTrue(command.canExecute("pizza"));
        command.allowed = false;

        assertFalse(command.execute("pizza").isSuccess());
        assertEquals(2, command.validations);
        assertEquals(0, command.executions);
    }

    @Test
    void repeatedExecutionsRunIndependently() {
        var command = new TrackingCommand();

        assertEquals("FIRST", command.execute("first").data());
        assertFalse(command.execute(null).isSuccess());
        assertEquals("SECOND", command.execute("second").data());
        assertEquals(3, command.validations);
        assertEquals(2, command.executions);
    }

    @Test
    void nullBusinessResultIsStillSuccessful() {
        var command = new TrackingCommand();
        command.returnNull = true;

        var result = command.execute("pizza");

        assertTrue(result.isSuccess());
        assertNull(result.data());
        assertNull(result.error());
        assertEquals(1, command.executions);
    }

    @Test
    void validationExceptionsPropagateWithoutExecuting() {
        var command = new TrackingCommand();
        var failure = new IllegalStateException("Validation unavailable");
        command.validationFailure = failure;

        assertSame(failure, assertThrows(IllegalStateException.class, () -> command.canExecute("pizza")));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> command.execute("pizza")));
        assertEquals(0, command.executions);
    }

    @Test
    void businessExceptionsPropagateWithoutReturningSuccess() {
        var command = new TrackingCommand();
        var failure = new UnsupportedOperationException("Not implemented yet");
        command.executionFailure = failure;

        assertSame(failure, assertThrows(UnsupportedOperationException.class, () -> command.execute("pizza")));
        assertEquals(1, command.validations);
        assertEquals(1, command.executions);
    }

    private class TrackingCommand extends AbstractCommand<String, String> {
        private int validations;
        private int executions;
        private String receivedInput;
        private boolean allowed = true;
        private boolean returnNull;
        private RuntimeException validationFailure;
        private RuntimeException executionFailure;

        @Override
        protected CommandValidationOutcome validate(String input) {
            validations++;
            if (validationFailure != null) {
                throw validationFailure;
            }
            return allowed && input != null
                    ? CommandValidationOutcome.success() : CommandValidationOutcome.failure(error);
        }

        @Override
        protected String executeInternal(String input) {
            executions++;
            receivedInput = input;
            if (executionFailure != null) {
                throw executionFailure;
            }
            return returnNull ? null : input.toUpperCase(java.util.Locale.ROOT);
        }
    }
}
