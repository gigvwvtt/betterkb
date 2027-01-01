package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class DebugLogArchiveBuilderTest {
    private File tempDir;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("bkb-share-test").toFile();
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

    private File writeLogs() throws IOException {
        File logs = new File(tempDir, "logs");
        assertTrue(logs.mkdirs());
        String day = "2027-01-01";
        write(new File(logs, "betterkb-perf-" + day + ".log"),
                "lvl=debug src=typing ev=tap label=\"а\" word=\"секрет\" count=2 "
                        + "cands=\"секрет,слово\"\n"
                        + "lvl=debug src=autocorrect ev=decision typed=\"секрет\" cand=\"слово\" "
                        + "gate=\"confidence_gate\" accepted=true\n");
        write(new File(logs, "betterkb-perf-" + day + ".1.log"),
                "lvl=debug src=typing ev=commit typed=\"секрет\" from=\"секрет\" "
                        + "to=\"слово\" count=2 cands=\"секрет,слово\"\n");
        write(new File(logs, "ignored.txt"), "do not include\n");
        return logs;
    }

    private static void write(File file, String text) throws IOException {
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static Map<String, String> unzip(byte[] zip) throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                in.transferTo(out);
                entries.put(entry.getName(), text(out.toByteArray()));
                in.closeEntry();
            }
        }
        return entries;
    }

    @Test
    public void buildsRedactedZipWithCorrelatedTokensAndUnchangedMetrics() throws IOException {
        File logs = writeLogs();
        File outDir = new File(tempDir, "share");
        assertTrue(outDir.mkdirs());
        File stale = new File(outDir, "betterkb-logs-old.zip");
        write(stale, "stale");
        File unrelated = new File(outDir, "keep.txt");
        write(unrelated, "keep");
        String metrics = "metric name=typing.tap count=5 min=1 max=2 sum=8 avg=1\n";
        String coreMetrics = "metric name=core.tap count=1 min=1 max=1 sum=1 avg=1\n";

        DebugLogArchiveBuilder.Result result = DebugLogArchiveBuilder.build(
                logs, metrics, coreMetrics, outDir, "betterkb-logs-20270101-120000",
                1767225600000L, true, false, null);
        assertTrue(result.ok);
        assertTrue(result.redacted);
        assertFalse(result.encrypted);
        assertEquals(2, result.logFiles);
        assertEquals(4, result.entries);
        assertNotNull(result.file);
        assertEquals("betterkb-logs-20270101-120000.zip", result.file.getName());
        assertEquals(result.file.length(), result.bytes);
        assertFalse(stale.exists());
        assertTrue(unrelated.exists());

        Map<String, String> entries = unzip(Files.readAllBytes(result.file.toPath()));
        assertEquals(4, entries.size());
        assertTrue(entries.containsKey("betterkb-perf-2027-01-01.log"));
        assertTrue(entries.containsKey("betterkb-perf-2027-01-01.1.log"));
        assertEquals(metrics, entries.get("metrics.txt"));
        assertEquals(coreMetrics, entries.get("core-metrics.txt"));

        String first = entries.get("betterkb-perf-2027-01-01.log");
        String second = entries.get("betterkb-perf-2027-01-01.1.log");
        for (String raw : new String[]{"секрет", "слово", "label=\"а\""}) {
            assertFalse(first.contains(raw));
            assertFalse(second.contains(raw));
        }
        assertTrue(first.contains("ev=tap"));
        assertTrue(first.contains("gate=\"confidence_gate\""));
        assertTrue(first.contains("accepted=true"));
        assertTrue(first.contains("count=2"));
        assertTrue(second.contains("count=2"));

        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("word=\"(u\\d+_[0-9a-f]{10})\"").matcher(first);
        assertTrue(m.find());
        String wordToken = m.group(1);
        assertTrue(first.contains("cands=\"" + wordToken + ","));
        assertTrue(second.contains("from=\"" + wordToken + "\""));
        assertTrue(second.contains("typed=\"" + wordToken + "\""));
    }

    @Test
    public void encryptedZipHasNoPlaintextAndDecryptsToRedactedArchive() throws Exception {
        File logs = writeLogs();
        File outDir = new File(tempDir, "share-enc");
        char[] pass = "owner-passphrase".toCharArray();
        DebugLogArchiveBuilder.Result result = DebugLogArchiveBuilder.build(
                logs, "metric name=x count=1 min=1 max=1 sum=1 avg=1\n", "", outDir,
                "betterkb-logs-20270101-120001", 1767225600000L, true, true, pass);
        assertTrue(result.ok);
        assertTrue(result.redacted);
        assertTrue(result.encrypted);
        assertTrue(result.file.getName().endsWith(".zip.enc"));
        assertFalse(new File(outDir, "betterkb-logs-20270101-120001.zip").exists());

        byte[] encrypted = Files.readAllBytes(result.file.toPath());
        assertFalse(text(encrypted).contains("секрет"));
        assertFalse(text(encrypted).contains("слово"));
        assertFalse(encrypted.length >= 2 && encrypted[0] == 'P' && encrypted[1] == 'K');

        byte[] zip = DebugLogCrypto.decrypt(encrypted, pass);
        Map<String, String> entries = unzip(zip);
        assertEquals(3, entries.size());
        String first = entries.get("betterkb-perf-2027-01-01.log");
        assertFalse(first.contains("секрет"));
        assertFalse(first.contains("слово"));
        assertTrue(first.contains("gate=\"confidence_gate\""));
        assertTrue(entries.get("metrics.txt").contains("metric name=x"));
    }

    @Test
    public void encryptionWorksIndependentlyOfRedaction() throws Exception {
        File logs = writeLogs();
        File outDir = new File(tempDir, "share-raw-enc");
        char[] pass = "owner-pass".toCharArray();
        DebugLogArchiveBuilder.Result result = DebugLogArchiveBuilder.build(
                logs, "", "", outDir, "betterkb-logs-20270101-120002",
                1767225600000L, false, true, pass);
        assertTrue(result.ok);
        assertFalse(result.redacted);
        assertTrue(result.encrypted);
        byte[] rawEncrypted = Files.readAllBytes(result.file.toPath());
        assertFalse(text(rawEncrypted).contains("секрет"));
        byte[] zip = DebugLogCrypto.decrypt(rawEncrypted, pass);
        Map<String, String> entries = unzip(zip);
        assertTrue(entries.get("betterkb-perf-2027-01-01.log").contains("секрет"));
    }

    @Test
    public void uniqueSaltAndIvMakeCiphertextsDifferent() throws Exception {
        File logs = writeLogs();
        char[] pass = "same-pass".toCharArray();
        File dirA = new File(tempDir, "enc-a");
        File dirB = new File(tempDir, "enc-b");
        DebugLogArchiveBuilder.Result a = DebugLogArchiveBuilder.build(
                logs, "", "", dirA, "betterkb-logs-a", 1767225600000L, true, true, pass);
        DebugLogArchiveBuilder.Result b = DebugLogArchiveBuilder.build(
                logs, "", "", dirB, "betterkb-logs-a", 1767225600000L, true, true, pass);
        assertTrue(a.ok);
        assertTrue(b.ok);
        byte[] bytesA = Files.readAllBytes(a.file.toPath());
        byte[] bytesB = Files.readAllBytes(b.file.toPath());
        assertFalse(Arrays.equals(bytesA, bytesB));
        assertTrue(unzip(DebugLogCrypto.decrypt(bytesA, pass)).containsKey("metrics.txt"));
        assertTrue(unzip(DebugLogCrypto.decrypt(bytesB, pass)).containsKey("metrics.txt"));
    }

    @Test
    public void missingPassphraseAndBadDestinationReturnErrors() throws IOException {
        File logs = writeLogs();
        File outDir = new File(tempDir, "share-errors");
        DebugLogArchiveBuilder.Result empty = DebugLogArchiveBuilder.build(
                logs, "", "", outDir, "betterkb-logs-empty", 1767225600000L,
                true, true, new char[0]);
        assertFalse(empty.ok);
        assertEquals("empty_passphrase", empty.error);
        assertEquals(0, outDir.listFiles() == null ? 0 : outDir.listFiles().length);

        File notDir = new File(tempDir, "not-dir");
        write(notDir, "x");
        DebugLogArchiveBuilder.Result bad = DebugLogArchiveBuilder.build(
                logs, "", "", notDir, "betterkb-logs-x", 1767225600000L, true, false, null);
        assertFalse(bad.ok);
        assertEquals("out_dir", bad.error);
    }

    @Test
    public void missingLogsStillProducesMetricsArchiveAndSanitizesBaseName() throws IOException {
        File outDir = new File(tempDir, "share-empty");
        DebugLogArchiveBuilder.Result result = DebugLogArchiveBuilder.build(
                new File(tempDir, "missing"), "metric name=m count=1 min=1 max=1 sum=1 avg=1\n",
                "", outDir, "../bad name with spaces", 1767225600000L, true, false, null);
        assertTrue(result.ok);
        assertEquals(0, result.logFiles);
        assertEquals(1, result.entries);
        assertFalse(result.file.getName().contains("bad"));
        assertTrue(result.file.getName().matches("betterkb-logs-\\d{8}-\\d{6}\\.zip"));
        Map<String, String> entries = unzip(Files.readAllBytes(result.file.toPath()));
        assertEquals(1, entries.size());
        assertArrayEquals("metric name=m count=1 min=1 max=1 sum=1 avg=1\n"
                .getBytes(StandardCharsets.UTF_8), entries.get("metrics.txt").getBytes(StandardCharsets.UTF_8));
    }
}
