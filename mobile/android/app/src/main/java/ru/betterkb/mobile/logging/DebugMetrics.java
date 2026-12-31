package ru.betterkb.mobile.logging;

import java.util.LinkedHashMap;
import java.util.Locale;

import ru.betterkb.mobile.BuildConfig;

/**
 * Bounded thread-safe counters and value histograms for debug diagnostics.
 * Mirrors the Blood `kb.logging.Metrics` contract on the Android boundary:
 * disabled is a cheap no-op, names are admitted up to a fixed cap, and
 * snapshots use the shared `metric name=...` line format.
 */
public final class DebugMetrics {
    public static final int DEFAULT_CAPACITY = 256;
    private static final Object LOCK = new Object();

    private static volatile boolean enabled;
    private static int capacity = DEFAULT_CAPACITY;
    private static final LinkedHashMap<String, Bucket> ENTRIES = new LinkedHashMap<>();
    private static long dropped;

    private DebugMetrics() {}

    private static final class Bucket {
        long count;
        long min;
        long max;
        long sum;

        Bucket(long value) {
            count = 1;
            min = value;
            max = value;
            sum = value;
        }

        void record(long value) {
            count++;
            if (value < min) min = value;
            if (value > max) max = value;
            sum += value;
        }
    }

    /** Configure the debug metrics gate. Release builds stay disabled. */
    public static void configure(boolean on, int maxEntries) {
        boolean active = BuildConfig.DEBUG && on;
        synchronized (LOCK) {
            enabled = active;
            capacity = maxEntries <= 0 ? DEFAULT_CAPACITY : maxEntries;
            ENTRIES.clear();
            dropped = 0L;
        }
    }

    public static void setEnabled(boolean on) {
        synchronized (LOCK) {
            configure(on, capacity);
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void increment(String name) {
        observe(name, 1L);
    }

    public static void observe(String name, long value) {
        if (!enabled || name == null || name.isEmpty()) return;
        synchronized (LOCK) {
            if (!enabled) return;
            Bucket bucket = ENTRIES.get(name);
            if (bucket == null) {
                if (ENTRIES.size() >= capacity) {
                    dropped++;
                    return;
                }
                ENTRIES.put(name, new Bucket(value));
                return;
            }
            bucket.record(value);
        }
    }

    public static long count(String name) {
        if (name == null) return 0L;
        synchronized (LOCK) {
            Bucket bucket = ENTRIES.get(name);
            return bucket == null ? 0L : bucket.count;
        }
    }

    public static long sum(String name) {
        if (name == null) return 0L;
        synchronized (LOCK) {
            Bucket bucket = ENTRIES.get(name);
            return bucket == null ? 0L : bucket.sum;
        }
    }

    public static long dropped() {
        synchronized (LOCK) {
            return dropped;
        }
    }

    public static int size() {
        synchronized (LOCK) {
            return ENTRIES.size();
        }
    }

    public static void clear() {
        synchronized (LOCK) {
            ENTRIES.clear();
            dropped = 0L;
        }
    }

    public static void resetForTests() {
        configure(false, DEFAULT_CAPACITY);
    }

    /** Snapshot in the same line format as Blood `Metrics.format_text`. */
    public static String snapshotText() {
        StringBuilder out = new StringBuilder();
        synchronized (LOCK) {
            for (java.util.Map.Entry<String, Bucket> entry : ENTRIES.entrySet()) {
                Bucket b = entry.getValue();
                long avg = b.count > 0 ? b.sum / b.count : 0L;
                out.append(String.format(Locale.US,
                        "metric name=%s count=%d min=%d max=%d sum=%d avg=%d%n",
                        entry.getKey(), b.count, b.min, b.max, b.sum, avg));
            }
            if (dropped > 0L) {
                out.append(String.format(Locale.US,
                        "metric name=metrics.dropped count=%d min=1 max=1 sum=%d avg=1%n",
                        dropped, dropped));
            }
        }
        return out.toString();
    }
}
