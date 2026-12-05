package com.awesomepizza.command.architecture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandErrorTest {
    @Test
    void preservesCodeAndMessage() {
        var error = new CommandError("NOT_IMPLEMENTED", "Not implemented yet");

        assertEquals("NOT_IMPLEMENTED", error.code());
        assertEquals("Not implemented yet", error.message());
    }

    @Test
    void equalityAndHashCodeIncludeBothFields() {
        var first = new CommandError("INVALID_INPUT", "Input is required");
        var equal = new CommandError("INVALID_INPUT", "Input is required");

        assertEquals(first, equal);
        assertEquals(first.hashCode(), equal.hashCode());
        assertNotEquals(first, new CommandError("OTHER", "Input is required"));
        assertNotEquals(first, new CommandError("INVALID_INPUT", "Other message"));
    }
}
