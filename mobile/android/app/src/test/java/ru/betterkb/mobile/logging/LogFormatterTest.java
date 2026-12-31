package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class LogFormatterTest {
    @Test
    public void formatsLevelTagAndSingleLineMessage() {
        long ms = 1767225600000L;
        String stamp = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.US));
        String line = LogFormatter.formatLine(new LogEvent(ms, LogLevel.WARN, "betterkb.perf", "a=1\nb=2"));
        assertEquals(stamp + " W/betterkb.perf: a=1\\nb=2", line);
    }

    @Test
    public void sanitizesCarriageReturns() {
        assertEquals("a\\nb\\nc", LogFormatter.singleLine("a\r\nb\rc"));
    }

    @Test
    public void dayNameMatchesLocalDate() {
        long ms = 1767225600000L;
        String expected = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString();
        assertEquals(expected, LogFormatter.dayFor(ms));
    }

    @Test
    public void parsesLogLevels() {
        assertEquals(LogLevel.DEBUG, LogLevel.parse("debug"));
        assertEquals(LogLevel.INFO, LogLevel.parse(" INFO "));
        assertEquals(LogLevel.WARN, LogLevel.parse("warning"));
        assertEquals(LogLevel.ERROR, LogLevel.parse("err"));
        assertNotNull(LogLevel.parse("E"));
        assertNull(LogLevel.parse("nope"));
        assertNull(LogLevel.parse(null));
    }
}
