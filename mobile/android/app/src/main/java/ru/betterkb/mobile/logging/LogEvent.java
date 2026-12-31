package ru.betterkb.mobile.logging;

/** Immutable log record passed from the facade to sinks. */
public final class LogEvent {
    public final long timeMs;
    public final LogLevel level;
    public final String tag;
    public final String message;
    final Runnable barrier;

    public LogEvent(long timeMs, LogLevel level, String tag, String message) {
        this.timeMs = timeMs;
        this.level = level == null ? LogLevel.DEBUG : level;
        this.tag = tag == null ? "" : tag;
        this.message = message == null ? "" : message;
        this.barrier = null;
    }

    LogEvent(long timeMs, LogLevel level, String tag, String message, Runnable barrier) {
        this.timeMs = timeMs;
        this.level = level == null ? LogLevel.DEBUG : level;
        this.tag = tag == null ? "" : tag;
        this.message = message == null ? "" : message;
        this.barrier = barrier;
    }
}
