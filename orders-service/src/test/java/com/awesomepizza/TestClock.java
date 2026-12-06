package com.awesomepizza;

import java.sql.Timestamp;
import java.time.Instant;

public class TestClock {
    public static Timestamp now() {
        return Timestamp.from(Instant.now());
    }
}
