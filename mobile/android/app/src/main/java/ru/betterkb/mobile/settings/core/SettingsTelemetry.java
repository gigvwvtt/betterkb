package ru.betterkb.mobile.settings.core;

import java.util.concurrent.TimeUnit;

import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;

/**
 * Structured debug-only observability for the settings frontend. Uses the
 * existing DebugLog/DebugMetrics facilities behind a single gate; release
 * builds stay silent because DebugLog.isEnabled() is false.
 */
public final class SettingsTelemetry {
    public static final String TAG = "betterkb.final";
    public static final String PREFIX = "variant.final.";
    private static final int MAX_FIELDS_CHARS = 280;

    /** Sink seam kept for unit tests; production uses the DebugLog sink only. */
    public interface Sink {
        boolean isEnabled();

        void log(String tag, String line);

        void count(String metric);

        void observe(String metric, long value);
    }

    private static final Sink DEBUG_SINK = new Sink() {
        @Override
        public boolean isEnabled() {
            return DebugLog.isEnabled();
        }

        @Override
        public void log(String tag, String line) {
            DebugLog.i(tag, line);
        }

        @Override
        public void count(String metric) {
            DebugMetrics.increment(metric);
        }

        @Override
        public void observe(String metric, long value) {
            DebugMetrics.observe(metric, value);
        }
    };

    private final Sink sink;

    public SettingsTelemetry() {
        this(DEBUG_SINK);
    }

    public SettingsTelemetry(Sink sink) {
        this.sink = sink == null ? DEBUG_SINK : sink;
    }

    public boolean isEnabled() {
        return sink.isEnabled();
    }

    public long startNanos() {
        return System.nanoTime();
    }

    public void event(String event, String fields) {
        if (!sink.isEnabled() || event == null || event.isEmpty()) return;
        sink.count(PREFIX + event);
        sink.log(TAG, formatLine(event, fields));
    }

    public void timed(String event, String fields, long startNanos) {
        if (!sink.isEnabled() || event == null || event.isEmpty()) return;
        long elapsedMs = Math.max(0L, TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startNanos));
        String extra = fields == null || fields.isEmpty() ? "" : fields;
        String timedFields = extra.isEmpty()
                ? "duration_ms=" + elapsedMs : extra + " duration_ms=" + elapsedMs;
        sink.count(PREFIX + event);
        sink.observe(PREFIX + event + ".ms", elapsedMs);
        sink.log(TAG, formatLine(event, timedFields));
    }

    public void count(String metricSuffix) {
        if (!sink.isEnabled() || metricSuffix == null || metricSuffix.isEmpty()) return;
        sink.count(PREFIX + metricSuffix);
    }

    public void observe(String metricSuffix, long value) {
        if (!sink.isEnabled() || metricSuffix == null || metricSuffix.isEmpty()) return;
        sink.observe(PREFIX + metricSuffix, value);
    }

    public static String formatLine(String event, String fields) {
        StringBuilder line = new StringBuilder("ev=").append(PREFIX).append(event);
        String clean = sanitizeFields(fields);
        if (!clean.isEmpty()) line.append(' ').append(clean);
        return line.toString();
    }

    static String sanitizeFields(String fields) {
        if (fields == null) return "";
        String clean = fields.replace("\r\n", " ")
                .replace('\r', ' ')
                .replace('\n', ' ')
                .trim();
        if (clean.length() > MAX_FIELDS_CHARS) {
            clean = clean.substring(0, MAX_FIELDS_CHARS - 3) + "...";
        }
        return clean;
    }
}
