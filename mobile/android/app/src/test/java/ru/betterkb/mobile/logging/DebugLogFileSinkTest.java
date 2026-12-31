package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

public class DebugLogFileSinkTest {
    private static final long DAY1 = 1767225600000L;
    private static final long DAY2 = DAY1 + 24L * 60L * 60L * 1000L;

    private File tempDir;

    private static final class FixedClock implements DebugLogFileSink.TimeSource {
        long now;
        FixedClock(long now) { this.now = now; }
        @Override public long nowMs() { return now; }
    }

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("bkb-log-test").toFile();
    }

    @After
    public void tearDown() throws IOException {
        try (Stream<Path> walk = Files.walk(tempDir.toPath())) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
        }
    }

    private DebugLogConfig config(File dir, long maxBytes, int maxFiles) {
        return new DebugLogConfig(true, LogLevel.DEBUG, dir, DebugLogConfig.DEFAULT_PREFIX,
                maxBytes, maxFiles, 64);
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void appendsAcrossSessionsAndDays() throws IOException {
        File logs = new File(tempDir, "logs");
        DebugLogFileSink first = new DebugLogFileSink(config(logs, 4096, 5), new FixedClock(DAY1));
        assertTrue(first.appendLine("line-one", DAY1));
        first.close();
        DebugLogFileSink second = new DebugLogFileSink(config(logs, 4096, 5), new FixedClock(DAY1 + 1000L));
        assertTrue(second.appendLine("line-two", DAY1 + 1000L));
        second.close();
        File day1 = new File(logs, "betterkb-perf-" + LogFormatter.dayFor(DAY1) + ".log");
        assertEquals("line-one\nline-two\n", read(day1));
        DebugLogFileSink third = new DebugLogFileSink(config(logs, 4096, 5), new FixedClock(DAY2));
        third.write(new LogEvent(DAY2, LogLevel.INFO, "betterkb.perf", "day-two"));
        third.close();
        File day2 = new File(logs, "betterkb-perf-" + LogFormatter.dayFor(DAY2) + ".log");
        assertTrue(day2.isFile());
        assertTrue(read(day2).contains("I/betterkb.perf: day-two"));
    }

    @Test
    public void rotatesBySizeAndRetainsNewestFiles() throws IOException {
        File logs = new File(tempDir, "logs");
        DebugLogFileSink sink = new DebugLogFileSink(config(logs, 18, 3), new FixedClock(DAY1));
        for (int i = 1; i <= 8; i++) {
            assertTrue(sink.appendLine("line-" + i, DAY1 + i));
            sink.flush();
        }
        sink.close();
        String day = LogFormatter.dayFor(DAY1);
        assertTrue(new File(logs, "betterkb-perf-" + day + ".log").isFile());
        assertTrue(new File(logs, "betterkb-perf-" + day + ".1.log").isFile());
        assertTrue(new File(logs, "betterkb-perf-" + day + ".2.log").isFile());
        assertFalse(new File(logs, "betterkb-perf-" + day + ".3.log").exists());
        assertEquals(3, logs.listFiles().length);
        assertTrue(read(new File(logs, "betterkb-perf-" + day + ".log")).contains("line-8"));
    }

    @Test
    public void prunesOldDaysBeyondCap() throws IOException {
        File logs = new File(tempDir, "logs");
        DebugLogFileSink sink = new DebugLogFileSink(config(logs, 4096, 2), new FixedClock(DAY1));
        assertTrue(sink.appendLine("day1", DAY1));
        assertTrue(sink.appendLine("day2", DAY2));
        assertTrue(sink.appendLine("day3", DAY2 + 24L * 60L * 60L * 1000L));
        sink.close();
        assertFalse(new File(logs, "betterkb-perf-" + LogFormatter.dayFor(DAY1) + ".log").exists());
        assertTrue(new File(logs, "betterkb-perf-" + LogFormatter.dayFor(DAY2) + ".log").isFile());
        assertEquals(2, logs.listFiles().length);
    }

    @Test
    public void disabledConfigCreatesNoFiles() {
        File logs = new File(tempDir, "disabled-logs");
        DebugLogConfig disabled = new DebugLogConfig(false, LogLevel.DEBUG, logs,
                DebugLogConfig.DEFAULT_PREFIX, 1024, 3, 16);
        DebugLogFileSink sink = new DebugLogFileSink(disabled, new FixedClock(DAY1));
        assertFalse(sink.appendLine("ignored", DAY1));
        sink.write(new LogEvent(DAY1, LogLevel.ERROR, "tag", "ignored"));
        sink.flush();
        sink.close();
        assertFalse(logs.exists());
    }

    @Test
    public void storageFailuresNeverThrow() throws IOException {
        File regularFile = new File(tempDir, "not-a-dir");
        assertTrue(regularFile.createNewFile());
        DebugLogFileSink blockedDir = new DebugLogFileSink(config(regularFile, 1024, 3), new FixedClock(DAY1));
        assertFalse(blockedDir.appendLine("lost", DAY1));
        blockedDir.write(new LogEvent(DAY1, LogLevel.INFO, "tag", "lost"));
        blockedDir.close();

        File logs = new File(tempDir, "logs-dir-collision");
        assertTrue(logs.mkdirs());
        String day = LogFormatter.dayFor(DAY1);
        assertTrue(new File(logs, "betterkb-perf-" + day + ".log").mkdirs());
        DebugLogFileSink collision = new DebugLogFileSink(config(logs, 1024, 3), new FixedClock(DAY1));
        assertFalse(collision.appendLine("lost", DAY1));
        collision.flush();
        collision.close();
    }

    @Test
    public void flushPersistsLinesForImmediateRead() throws IOException {
        File logs = new File(tempDir, "logs");
        DebugLogFileSink sink = new DebugLogFileSink(config(logs, 1024, 3), new FixedClock(DAY1));
        assertTrue(sink.appendLine("first", DAY1));
        sink.flush();
        File active = new File(logs, "betterkb-perf-" + LogFormatter.dayFor(DAY1) + ".log");
        assertEquals("first\n", read(active));
        sink.close();
    }
}
