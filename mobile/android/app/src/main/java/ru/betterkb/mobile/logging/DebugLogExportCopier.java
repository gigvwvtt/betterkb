package ru.betterkb.mobile.logging;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java copy of on-device debug log files plus metric snapshots into an
 * export directory. Used by the debug-only broadcast/export path so logs are
 * readable with `adb pull` even when `run-as` is unavailable. Every failure is
 * swallowed and reported via the result status.
 */
public final class DebugLogExportCopier {
    private static final String LOG_PREFIX = "betterkb-perf-";
    private static final String METRICS_FILE = "metrics.txt";
    private static final String CORE_METRICS_FILE = "core-metrics.txt";

    public static final class Result {
        public final File directory;
        public final int files;
        public final long bytes;
        public final boolean ok;

        Result(File directory, int files, long bytes, boolean ok) {
            this.directory = directory;
            this.files = files;
            this.bytes = bytes;
            this.ok = ok;
        }
    }

    private DebugLogExportCopier() {}

    public static Result copy(File logsDir, File destDir, String metricsText, String coreMetricsText) {
        if (destDir == null) return new Result(null, 0, 0L, false);
        boolean ok = true;
        int files = 0;
        long bytes = 0L;
        try {
            if (!destDir.isDirectory() && !destDir.mkdirs() && !destDir.isDirectory()) {
                return new Result(destDir, 0, 0L, false);
            }
            cleanManagedFiles(destDir);
            List<File> sources = new ArrayList<>();
            if (logsDir != null && logsDir.isDirectory()) {
                File[] listed = logsDir.listFiles();
                if (listed != null) {
                    for (File file : listed) {
                        if (file.isFile() && isLogFile(file.getName())) sources.add(file);
                    }
                }
            }
            for (File source : sources) {
                try {
                    File target = new File(destDir, source.getName());
                    Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    makeReadable(target);
                    files++;
                    bytes += target.length();
                } catch (IOException | RuntimeException ex) {
                    ok = false;
                }
            }
            ok &= writeText(new File(destDir, METRICS_FILE), metricsText, false);
            if (coreMetricsText != null && !coreMetricsText.isEmpty()) {
                ok &= writeText(new File(destDir, CORE_METRICS_FILE), coreMetricsText, true);
            }
            if (metricsText != null && !metricsText.isEmpty()) {
                bytes += new File(destDir, METRICS_FILE).length();
            }
            if (coreMetricsText != null && !coreMetricsText.isEmpty()) {
                bytes += new File(destDir, CORE_METRICS_FILE).length();
            }
        } catch (RuntimeException ex) {
            ok = false;
        }
        return new Result(destDir, files, bytes, ok);
    }

    private static boolean isLogFile(String name) {
        if (name == null) return false;
        if (!name.startsWith(LOG_PREFIX) || !name.endsWith(".log")) return false;
        String middle = name.substring(LOG_PREFIX.length(), name.length() - 4);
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

    private static void cleanManagedFiles(File destDir) {
        File[] listed = destDir.listFiles();
        if (listed == null) return;
        for (File file : listed) {
            String name = file.getName();
            if (isLogFile(name) || METRICS_FILE.equals(name) || CORE_METRICS_FILE.equals(name)) {
                try {
                    if (file.isFile()) file.delete();
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    private static boolean writeText(File target, String text, boolean skipEmpty) {
        if (text == null) text = "";
        if (skipEmpty && text.isEmpty()) return true;
        try (FileOutputStream out = new FileOutputStream(target, false)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            makeReadable(target);
            return true;
        } catch (IOException | RuntimeException ex) {
            return false;
        }
    }

    private static void makeReadable(File file) {
        if (file != null) {
            //noinspection ResultOfMethodCallIgnored
            file.setReadable(true, false);
        }
    }
}
