package ru.betterkb.mobile.logging;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Append-only daily file sink with size rotation and retention caps.
 * Plain Java so JUnit can exercise it without an Android runtime.
 */
public final class DebugLogFileSink implements LogSink {
    interface TimeSource {
        long nowMs();
    }

    private final boolean enabled;
    private final File directory;
    private final String prefix;
    private final long maxFileBytes;
    private final int maxFiles;
    private final TimeSource timeSource;

    private BufferedWriter writer;
    private File openFile;

    public DebugLogFileSink(DebugLogConfig config) {
        this(config, System::currentTimeMillis);
    }

    DebugLogFileSink(DebugLogConfig config, TimeSource timeSource) {
        this.enabled = config != null && config.enabled;
        this.directory = config == null ? null : config.directory;
        this.prefix = config == null ? DebugLogConfig.DEFAULT_PREFIX : config.filePrefix;
        this.maxFileBytes = config == null ? DebugLogConfig.DEFAULT_MAX_FILE_BYTES : config.maxFileBytes;
        this.maxFiles = config == null ? DebugLogConfig.DEFAULT_MAX_FILES : config.maxFiles;
        this.timeSource = timeSource;
    }

    @Override
    public void write(LogEvent event) {
        if (!enabled || event == null) return;
        appendLine(LogFormatter.formatLine(event), event.timeMs);
        flush();
    }

    /** Append one formatted line for the given wall-clock time. Never throws. */
    synchronized boolean appendLine(String line, long nowMs) {
        if (!enabled) return false;
        String safe = LogFormatter.singleLine(line);
        if (safe.isEmpty()) return true;
        if (directory == null) return false;
        try {
            if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
                return false;
            }
            String day = LogFormatter.dayFor(nowMs);
            File active = activeFile(day);
            if (active.isDirectory()) return false;
            long bytes = safe.getBytes(StandardCharsets.UTF_8).length + 1L;
            if (active.length() > 0L && active.length() + bytes > maxFileBytes) {
                rotate(day);
            }
            boolean changedFile = !active.equals(openFile);
            openWriter(active);
            writer.write(safe);
            writer.newLine();
            if (changedFile) prune();
            return true;
        } catch (IOException | RuntimeException ex) {
            closeWriter();
            DebugMetrics.increment("logging.file_write_fail");
            return false;
        }
    }

    @Override
    public synchronized void flush() {
        if (writer == null) return;
        try {
            writer.flush();
        } catch (IOException | RuntimeException ex) {
            closeWriter();
            DebugMetrics.increment("logging.file_write_fail");
        }
    }

    @Override
    public synchronized void close() {
        closeWriter();
    }

    private void openWriter(File file) throws IOException {
        if (writer != null && openFile != null && openFile.equals(file)) return;
        closeWriter();
        FileOutputStream out = new FileOutputStream(file, true);
        writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        openFile = file;
    }

    private void closeWriter() {
        if (writer != null) {
            try {
                writer.flush();
                writer.close();
            } catch (IOException | RuntimeException ignored) {
            }
        }
        writer = null;
        openFile = null;
    }

    private File activeFile(String day) {
        return new File(directory, prefix + day + ".log");
    }

    private File archiveFile(String day, int index) {
        return new File(directory, prefix + day + "." + index + ".log");
    }

    private void rotate(String day) {
        closeWriter();
        File active = activeFile(day);
        if (maxFiles <= 1) {
            deleteQuietly(active);
            prune();
            return;
        }
        for (int i = maxFiles - 2; i >= 1; i--) {
            File src = archiveFile(day, i);
            File dst = archiveFile(day, i + 1);
            if (src.exists()) {
                deleteQuietly(dst);
                if (!src.renameTo(dst)) deleteQuietly(src);
            }
        }
        File first = archiveFile(day, 1);
        if (active.exists()) {
            deleteQuietly(first);
            if (!active.renameTo(first)) deleteQuietly(active);
        }
        prune();
    }

    private void prune() {
        if (directory == null) return;
        File[] files = directory.listFiles();
        if (files == null) return;
        List<NamedFile> logs = new ArrayList<>();
        for (File file : files) {
            NamedFile parsed = parseName(file);
            if (parsed != null) logs.add(parsed);
        }
        if (logs.size() <= maxFiles) return;
        Collections.sort(logs, NEWEST_FIRST);
        for (int i = maxFiles; i < logs.size(); i++) {
            deleteQuietly(logs.get(i).file);
        }
    }

    private NamedFile parseName(File file) {
        String name = file.getName();
        if (!name.startsWith(prefix) || !name.endsWith(".log")) return null;
        String middle = name.substring(prefix.length(), name.length() - 4);
        if (middle.length() < 10) return null;
        String day = middle.substring(0, 10);
        if (day.charAt(4) != '-' || day.charAt(7) != '-') return null;
        int index = 0;
        if (middle.length() > 10) {
            if (middle.charAt(10) != '.') return null;
            try {
                index = Integer.parseInt(middle.substring(11));
            } catch (NumberFormatException ex) {
                return null;
            }
            if (index <= 0) return null;
        }
        return new NamedFile(file, day, index);
    }

    private static void deleteQuietly(File file) {
        if (file == null) return;
        try {
            if (file.exists()) file.delete();
        } catch (RuntimeException ignored) {
        }
    }

    private static final class NamedFile {
        final File file;
        final String day;
        final int index;

        NamedFile(File file, String day, int index) {
            this.file = file;
            this.day = day;
            this.index = index;
        }
    }

    private static final Comparator<NamedFile> NEWEST_FIRST = (a, b) -> {
        int byDay = b.day.compareTo(a.day);
        if (byDay != 0) return byDay;
        return Integer.compare(a.index, b.index);
    };
}
