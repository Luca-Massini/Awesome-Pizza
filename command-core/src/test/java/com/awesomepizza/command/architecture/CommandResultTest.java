package com.awesomepizza.command.architecture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandResultTest {
    @Test
    void successPreservesPayloadAndHasNoError() {
        var data = new Object();
        var result = CommandResult.success(data);

        assertTrue(result.isSuccess());
        assertSame(data, result.data());
        assertNull(result.error());
    }

    @Test
    void successfulVoidResultCanHaveNullData() {
        CommandResult<Void> result = CommandResult.success(null);

        assertTrue(result.isSuccess());
        assertNull(result.data());
        assertNull(result.error());
    }

    @Test
    void failurePreservesErrorAndHasNoData() {
        var error = new CommandError("NOT_IMPLEMENTED", "Not implemented yet");
        CommandResult<String> result = CommandResult.failure(error);

        assertFalse(result.isSuccess());
        assertNull(result.data());
        assertSame(error, result.error());
    }

    @Test
    void recordEqualityAndHashCodeUsePayloadAndError() {
        var first = CommandResult.success("pizza");
        var equal = CommandResult.success("pizza");

        assertEquals(first, equal);
        assertEquals(first.hashCode(), equal.hashCode());
        assertNotEquals(first, CommandResult.success("different"));
        assertNotEquals(first, CommandResult.failure(new CommandError("FAILED", "Failed")));
    }
}
