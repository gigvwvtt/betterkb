package ru.betterkb.mobile.logging;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Pure line formatting for file and logcat sinks. */
public final class LogFormatter {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.US);

    private LogFormatter() {}

    public static String singleLine(String value) {
        if (value == null) return "";
        return value.replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace("\n", "\\n");
    }

    public static String formatLine(LogEvent event) {
        String stamp = Instant.ofEpochMilli(event.timeMs)
                .atZone(ZoneId.systemDefault())
                .format(TIME);
        return stamp + " " + event.level.letter + "/" + singleLine(event.tag) + ": " + singleLine(event.message);
    }

    public static String dayFor(long nowMs) {
        return Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate().toString();
    }
}
