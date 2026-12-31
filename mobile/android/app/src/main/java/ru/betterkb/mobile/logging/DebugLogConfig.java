package ru.betterkb.mobile.logging;

import java.io.File;

/** Configuration for the logging facade and its file sink. */
public final class DebugLogConfig {
    public static final String DEFAULT_PREFIX = "betterkb-perf-";
    public static final long DEFAULT_MAX_FILE_BYTES = 2L * 1024L * 1024L;
    public static final int DEFAULT_MAX_FILES = 5;
    public static final int DEFAULT_QUEUE_CAPACITY = 2048;

    public final boolean enabled;
    public final LogLevel minLevel;
    public final File directory;
    public final String filePrefix;
    public final long maxFileBytes;
    public final int maxFiles;
    public final int queueCapacity;

    public DebugLogConfig(boolean enabled, LogLevel minLevel, File directory, String filePrefix,
                          long maxFileBytes, int maxFiles, int queueCapacity) {
        this.enabled = enabled;
        this.minLevel = minLevel == null ? LogLevel.DEBUG : minLevel;
        this.directory = directory;
        this.filePrefix = filePrefix == null || filePrefix.isEmpty() ? DEFAULT_PREFIX : filePrefix;
        this.maxFileBytes = maxFileBytes <= 0L ? DEFAULT_MAX_FILE_BYTES : maxFileBytes;
        this.maxFiles = maxFiles <= 0 ? DEFAULT_MAX_FILES : maxFiles;
        this.queueCapacity = queueCapacity <= 0 ? DEFAULT_QUEUE_CAPACITY : queueCapacity;
    }

    public static DebugLogConfig disabled() {
        return new DebugLogConfig(false, LogLevel.ERROR, null, DEFAULT_PREFIX,
                DEFAULT_MAX_FILE_BYTES, DEFAULT_MAX_FILES, 1);
    }

    public static DebugLogConfig debugDefaults(File filesDir) {
        File directory = filesDir == null ? new File("logs") : new File(filesDir, "logs");
        return new DebugLogConfig(true, LogLevel.DEBUG, directory, DEFAULT_PREFIX,
                DEFAULT_MAX_FILE_BYTES, DEFAULT_MAX_FILES, DEFAULT_QUEUE_CAPACITY);
    }

    public DebugLogConfig withEnabled(boolean enabled) {
        return new DebugLogConfig(enabled, minLevel, directory, filePrefix, maxFileBytes, maxFiles, queueCapacity);
    }

    public DebugLogConfig withMinLevel(LogLevel level) {
        return new DebugLogConfig(enabled, level, directory, filePrefix, maxFileBytes, maxFiles, queueCapacity);
    }

    public DebugLogConfig withDirectory(File directory) {
        return new DebugLogConfig(enabled, minLevel, directory, filePrefix, maxFileBytes, maxFiles, queueCapacity);
    }

    public DebugLogConfig withLimits(long maxFileBytes, int maxFiles) {
        return new DebugLogConfig(enabled, minLevel, directory, filePrefix, maxFileBytes, maxFiles, queueCapacity);
    }

    public DebugLogConfig withQueueCapacity(int queueCapacity) {
        return new DebugLogConfig(enabled, minLevel, directory, filePrefix, maxFileBytes, maxFiles, queueCapacity);
    }
}
