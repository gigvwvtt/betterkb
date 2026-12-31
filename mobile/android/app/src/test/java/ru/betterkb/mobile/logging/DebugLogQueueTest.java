package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import ru.betterkb.mobile.BuildConfig;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

public class DebugLogQueueTest {
    private File tempDir;

    @Before
    public void setUp() throws IOException {
        assumeTrue(BuildConfig.DEBUG);
        DebugLog.shutdown();
        DebugMetrics.resetForTests();
        tempDir = Files.createTempDirectory("bkb-log-queue-test").toFile();
    }

    @After
    public void tearDown() throws IOException {
        DebugLog.shutdown();
        DebugMetrics.resetForTests();
        try (Stream<Path> walk = Files.walk(tempDir.toPath())) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        }
    }

    @Test
    public void queuedEventsFlushToFileSinkAndShutdownStopsWorker() throws IOException {
        File logs = new File(tempDir, "logs");
        DebugLogConfig config = new DebugLogConfig(true, LogLevel.DEBUG, logs,
                DebugLogConfig.DEFAULT_PREFIX, 4096, 3, 64);
        DebugLog.configureForTests(config, Collections.singletonList(new DebugLogFileSink(config)));
        assertTrue(DebugLog.isEnabled());
        DebugLog.d("betterkb.perf", "ev=queue.test n=1");
        assertTrue(DebugLog.flush(2000L));
        File active = new File(logs, "betterkb-perf-" + LogFormatter.dayFor(System.currentTimeMillis()) + ".log");
        assertTrue(active.isFile());
        String text = new String(Files.readAllBytes(active.toPath()), StandardCharsets.UTF_8);
        assertTrue(text.contains("ev=queue.test n=1"));
        assertEquals(0L, DebugLog.droppedCount());
        DebugLog.shutdown();
        assertEquals(0L, DebugLog.sinkErrorCount());
    }

    @Test
    public void fullQueueDropsEventsAndRecordsMetric() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        LogSink blocking = new LogSink() {
            private boolean first = true;

            @Override
            public void write(LogEvent event) {
                if (first) {
                    first = false;
                    entered.countDown();
                    try {
                        release.await(2, TimeUnit.SECONDS);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        };
        DebugLogConfig config = new DebugLogConfig(true, LogLevel.DEBUG, new File(tempDir, "unused"),
                DebugLogConfig.DEFAULT_PREFIX, 1024, 2, 1);
        DebugLog.configureForTests(config, Collections.singletonList(blocking));
        DebugLog.d("t", "first");
        assertTrue(entered.await(2, TimeUnit.SECONDS));
        DebugLog.d("t", "second");
        DebugLog.d("t", "third");
        assertEquals(1L, DebugLog.droppedCount());
        assertTrue(DebugMetrics.count("logging.queue_dropped") >= 1L);
        release.countDown();
        assertTrue(DebugLog.flush(2000L));
    }
}
