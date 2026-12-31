package ru.betterkb.mobile.logging;

/** Severity levels shared by debug and future opt-in logging paths. */
public enum LogLevel {
    DEBUG(0, 'D'),
    INFO(1, 'I'),
    WARN(2, 'W'),
    ERROR(3, 'E');

    public final int priority;
    public final char letter;

    LogLevel(int priority, char letter) {
        this.priority = priority;
        this.letter = letter;
    }

    public static LogLevel parse(String value) {
        if (value == null) return null;
        String v = value.trim().toLowerCase(java.util.Locale.US);
        switch (v) {
            case "debug":
            case "d":
                return DEBUG;
            case "info":
            case "i":
                return INFO;
            case "warn":
            case "warning":
            case "w":
                return WARN;
            case "error":
            case "err":
            case "e":
                return ERROR;
            default:
                return null;
        }
    }
}
