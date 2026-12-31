package ru.betterkb.mobile.logging;

/**
 * Destination for structured log events. Current debug builds fan out to
 * logcat and a private rotating file; future opt-in paths can add another sink
 * without changing call sites.
 */
public interface LogSink {
    void write(LogEvent event);

    default void flush() {}

    default void close() {}
}
