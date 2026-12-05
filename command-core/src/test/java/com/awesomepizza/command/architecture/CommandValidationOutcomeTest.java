package com.awesomepizza.command.architecture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandValidationOutcomeTest {
    @Test
    void successAllowsExecutionWithoutError() {
        var outcome = CommandValidationOutcome.success();

        assertTrue(outcome.successful());
        assertNull(outcome.error());
    }

    @Test
    void failureDisallowsExecutionAndPreservesError() {
        var error = new CommandError("INVALID_INPUT", "Input is required");
        var outcome = CommandValidationOutcome.failure(error);

        assertFalse(outcome.successful());
        assertSame(error, outcome.error());
    }

    @Test
    void creatingAnotherOutcomeDoesNotChangeExistingOutcome() {
        var error = new CommandError("INVALID_INPUT", "Input is required");
        var failed = CommandValidationOutcome.failure(error);
        var successful = CommandValidationOutcome.success();

        assertFalse(failed.successful());
        assertSame(error, failed.error());
        assertTrue(successful.successful());
        assertNull(successful.error());
    }
}
