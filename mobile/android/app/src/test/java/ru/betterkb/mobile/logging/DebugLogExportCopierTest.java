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
import java.nio.file.attribute.PosixFilePermission;
import java.util.Comparator;
import java.util.stream.Stream;

public class DebugLogExportCopierTest {
    private File tempDir;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("bkb-export-test").toFile();
    }

    @After
    public void tearDown() throws IOException {
        try (Stream<Path> walk = Files.walk(tempDir.toPath())) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        }
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void copiesLogsMetricsAndRemovesStaleManagedFiles() throws IOException {
        File logs = new File(tempDir, "logs");
        assertTrue(logs.mkdirs());
        Files.write(new File(logs, "betterkb-perf-2026-12-31.log").toPath(),
                "active\n".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(logs, "betterkb-perf-2026-12-31.1.log").toPath(),
                "rotated\n".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(logs, "other.txt").toPath(), "ignore\n".getBytes(StandardCharsets.UTF_8));
        File dest = new File(tempDir, "debug-logs");
        assertTrue(dest.mkdirs());
        Files.write(new File(dest, "betterkb-perf-2025-01-01.log").toPath(),
                "stale\n".getBytes(StandardCharsets.UTF_8));
        DebugLogExportCopier.Result result = DebugLogExportCopier.copy(
                logs, dest, "metric name=tap count=2 min=1 max=1 sum=2 avg=1\n", "metric name=core count=1\n");
        assertTrue(result.ok);
        assertEquals(2, result.files);
        assertTrue(result.bytes > 0);
        assertEquals("active\n", read(new File(dest, "betterkb-perf-2026-12-31.log")));
        assertEquals("rotated\n", read(new File(dest, "betterkb-perf-2026-12-31.1.log")));
        assertFalse(new File(dest, "other.txt").exists());
        assertFalse(new File(dest, "betterkb-perf-2025-01-01.log").exists());
        assertTrue(read(new File(dest, "metrics.txt")).contains("metric name=tap count=2"));
        assertTrue(read(new File(dest, "core-metrics.txt")).contains("metric name=core count=1"));
        assertTrue(Files.getPosixFilePermissions(new File(dest, "betterkb-perf-2026-12-31.log").toPath())
                .contains(PosixFilePermission.OTHERS_READ));
        assertTrue(Files.getPosixFilePermissions(new File(dest, "metrics.txt").toPath())
                .contains(PosixFilePermission.OTHERS_READ));
    }

    @Test
    public void missingSourceDirectoryStillWritesEmptyMetrics() {
        File logs = new File(tempDir, "missing");
        File dest = new File(tempDir, "export");
        DebugLogExportCopier.Result result = DebugLogExportCopier.copy(logs, dest, "", "");
        assertTrue(result.ok);
        assertEquals(0, result.files);
        assertTrue(new File(dest, "metrics.txt").isFile());
        assertFalse(new File(dest, "core-metrics.txt").exists());
    }

    @Test
    public void destinationFailureIsReportedNotThrown() throws IOException {
        File notDir = new File(tempDir, "file-not-dir");
        assertTrue(notDir.createNewFile());
        DebugLogExportCopier.Result result = DebugLogExportCopier.copy(null, notDir, "m", "");
        assertFalse(result.ok);
    }
}
