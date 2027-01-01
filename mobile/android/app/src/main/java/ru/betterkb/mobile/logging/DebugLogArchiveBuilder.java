package ru.betterkb.mobile.logging;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Pure-Java builder for the debug-only share archive. Reads bounded private
 * logs and metrics, optionally redacts user text with one per-export redactor
 * (so equal words correlate inside the archive), zips the result and
 * optionally encrypts the whole zip. Plaintext archive bytes exist only in
 * memory when encryption is enabled.
 */
public final class DebugLogArchiveBuilder {
    public static final String FILE_PREFIX = "betterkb-logs-";
    public static final String ZIP_EXT = ".zip";
    public static final String ENC_EXT = ".zip.enc";
    public static final long MAX_INPUT_BYTES = 16L * 1024L * 1024L;
    public static final int MAX_LOG_FILES = 20;

    public static final class Result {
        public final File file;
        public final int logFiles;
        public final int entries;
        public final long bytes;
        public final boolean redacted;
        public final boolean encrypted;
        public final boolean ok;
        public final String error;

        Result(File file, int logFiles, int entries, long bytes,
               boolean redacted, boolean encrypted, boolean ok, String error) {
            this.file = file;
            this.logFiles = logFiles;
            this.entries = entries;
            this.bytes = bytes;
            this.redacted = redacted;
            this.encrypted = encrypted;
            this.ok = ok;
            this.error = error;
        }
    }

    private DebugLogArchiveBuilder() {}

    public static Result build(File logsDir, String metricsText, String coreMetricsText, File outDir,
                               String baseName, long nowMs, boolean redact, boolean encrypt,
                               char[] passphrase) {
        if (outDir == null) return fail("out_dir", redact, encrypt);
        if (encrypt && (passphrase == null || passphrase.length == 0)) {
            return fail("empty_passphrase", redact, encrypt);
        }
        try {
            if (!outDir.isDirectory() && !outDir.mkdirs() && !outDir.isDirectory()) {
                return fail("out_dir", redact, encrypt);
            }
            cleanManagedFiles(outDir);
            List<File> sources = collectLogs(logsDir);
            String metrics = metricsText == null ? "" : metricsText;
            String coreMetrics = coreMetricsText == null ? "" : coreMetricsText;
            long inputBytes = metrics.getBytes(StandardCharsets.UTF_8).length;
            if (!coreMetrics.isEmpty()) {
                inputBytes += coreMetrics.getBytes(StandardCharsets.UTF_8).length;
            }
            for (File source : sources) {
                inputBytes += source.length();
                if (inputBytes > MAX_INPUT_BYTES) return fail("too_large", redact, encrypt);
            }
            byte[] zip = buildZip(sources, metrics, coreMetrics, redact);
            int entries = sources.size() + 1 + (coreMetrics.isEmpty() ? 0 : 1);
            String name = safeBaseName(baseName, nowMs);
            byte[] payload = null;
            File target;
            if (encrypt) {
                try {
                    payload = DebugLogCrypto.encrypt(zip, passphrase);
                } catch (GeneralSecurityException | RuntimeException ex) {
                    return fail("encrypt_failed", redact, encrypt);
                } finally {
                    Arrays.fill(zip, (byte) 0);
                }
                target = new File(outDir, name + ENC_EXT);
            } else {
                payload = zip;
                target = new File(outDir, name + ZIP_EXT);
            }
            try (FileOutputStream out = new FileOutputStream(target, false)) {
                out.write(payload);
            } catch (IOException | RuntimeException ex) {
                //noinspection ResultOfMethodCallIgnored
                target.delete();
                return fail("write_failed", redact, encrypt);
            } finally {
                if (encrypt && payload != null) Arrays.fill(payload, (byte) 0);
            }
            return new Result(target, sources.size(), entries, target.length(),
                    redact, encrypt, true, "");
        } catch (IOException | RuntimeException ex) {
            return fail("build_failed", redact, encrypt);
        }
    }

    private static byte[] buildZip(List<File> sources, String metricsText, String coreMetricsText,
                                   boolean redact) throws IOException {
        DebugLogRedactor redactor = redact ? new DebugLogRedactor() : null;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(buffer)) {
            for (File source : sources) {
                String text = new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8);
                if (redactor != null) text = redactor.redact(text);
                ZipEntry entry = new ZipEntry(source.getName());
                entry.setTime(0L);
                zip.putNextEntry(entry);
                zip.write(text.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            ZipEntry metrics = new ZipEntry("metrics.txt");
            metrics.setTime(0L);
            zip.putNextEntry(metrics);
            zip.write(metricsText.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            if (!coreMetricsText.isEmpty()) {
                ZipEntry core = new ZipEntry("core-metrics.txt");
                core.setTime(0L);
                zip.putNextEntry(core);
                zip.write(coreMetricsText.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return buffer.toByteArray();
    }

    private static List<File> collectLogs(File logsDir) {
        if (logsDir == null || !logsDir.isDirectory()) return Collections.emptyList();
        File[] listed = logsDir.listFiles();
        if (listed == null) return Collections.emptyList();
        List<File> out = new ArrayList<>();
        for (File file : listed) {
            if (file.isFile() && isLogFile(file.getName())) out.add(file);
        }
        Collections.sort(out, (a, b) -> a.getName().compareTo(b.getName()));
        if (out.size() > MAX_LOG_FILES) {
            out = new ArrayList<>(out.subList(out.size() - MAX_LOG_FILES, out.size()));
        }
        return out;
    }

    static boolean isLogFile(String name) {
        if (name == null) return false;
        if (!name.startsWith("betterkb-perf-") || !name.endsWith(".log")) return false;
        String middle = name.substring("betterkb-perf-".length(), name.length() - 4);
        if (middle.length() < 10) return false;
        String day = middle.substring(0, 10);
        if (day.charAt(4) != '-' || day.charAt(7) != '-') return false;
        for (int i = 0; i < 10; i++) {
            char c = day.charAt(i);
            if (i == 4 || i == 7) continue;
            if (c < '0' || c > '9') return false;
        }
        if (middle.length() == 10) return true;
        if (middle.charAt(10) != '.') return false;
        String suffix = middle.substring(11);
        if (suffix.isEmpty()) return false;
        for (int i = 0; i < suffix.length(); i++) {
            char c = suffix.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static void cleanManagedFiles(File outDir) {
        File[] listed = outDir.listFiles();
        if (listed == null) return;
        for (File file : listed) {
            if (file.getName().startsWith(FILE_PREFIX) && file.isFile()) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
    }

    private static String safeBaseName(String baseName, long nowMs) {
        if (baseName != null && baseName.matches("[A-Za-z0-9][A-Za-z0-9._-]*")
                && !baseName.contains("..")) {
            return baseName;
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US);
        return FILE_PREFIX + format.format(new Date(nowMs));
    }

    private static Result fail(String reason, boolean redacted, boolean encrypted) {
        return new Result(null, 0, 0, 0L, redacted, encrypted, false, reason);
    }
}
