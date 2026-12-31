package ru.betterkb.mobile.logging;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Process;
import android.util.Log;

import ru.betterkb.mobile.BuildConfig;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Debug-build persistent logging facade. Call sites use one level-based API;
 * the debug build fans out to logcat and a private rotating file, while
 * release builds are a no-op. Future opt-in sinks or levels can be wired in
 * {@link #configure(Context, DebugLogConfig, List)} without touching callers.
 */
public final class DebugLog {
    public static final String PERF_TAG = "betterkb.perf";
    private static final String SESSION_TAG = "betterkb.session";
    private static final Object LOCK = new Object();

    private static volatile boolean initialized;
    private static volatile boolean enabled;
    private static volatile LogLevel minLevel = LogLevel.DEBUG;
    private static volatile ArrayBlockingQueue<LogEvent> queue;
    private static volatile List<LogSink> sinks = new ArrayList<>();
    private static volatile Thread worker;
    private static volatile boolean running;
    private static final AtomicLong dropped = new AtomicLong();
    private static final AtomicLong sinkErrors = new AtomicLong();

    private DebugLog() {}

    /** True when the facade is active for this process. */
    public static boolean isEnabled() {
        return BuildConfig.DEBUG && enabled;
    }

    /** Initialize the standard debug sinks: logcat plus filesDir/logs. Idempotent. */
    public static void init(Context context) {
        if (!BuildConfig.DEBUG || context == null) return;
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        DebugLogConfig config = DebugLogConfig.debugDefaults(app.getFilesDir());
        List<LogSink> defaults = new ArrayList<>();
        defaults.add(new LogcatSink());
        defaults.add(new DebugLogFileSink(config));
        configure(app, config, defaults);
    }

    /**
     * Start a custom sink set. The only debug gate lives here (BuildConfig.DEBUG
     * via init/configure), so a future opt-in build can enable other sinks or
     * levels without rewriting call sites.
     */
    public static void configure(Context context, DebugLogConfig config, List<LogSink> configuredSinks) {
        if (!BuildConfig.DEBUG || context == null || config == null || !config.enabled
                || configuredSinks == null || configuredSinks.isEmpty()) {
            return;
        }
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        synchronized (LOCK) {
            if (initialized) return;
            startLocked(config, configuredSinks);
            long now = System.currentTimeMillis();
            enqueue(new LogEvent(now, LogLevel.INFO, SESSION_TAG, buildSessionHeader(app, now)));
        }
    }

    /** Test seam: starts the same worker/sinks without Android context plumbing. */
    static void configureForTests(DebugLogConfig config, List<LogSink> configuredSinks) {
        if (!BuildConfig.DEBUG || config == null || !config.enabled
                || configuredSinks == null || configuredSinks.isEmpty()) {
            return;
        }
        synchronized (LOCK) {
            if (initialized) return;
            startLocked(config, configuredSinks);
        }
    }

    private static void startLocked(DebugLogConfig config, List<LogSink> configuredSinks) {
        ArrayBlockingQueue<LogEvent> q = new ArrayBlockingQueue<>(config.queueCapacity);
        List<LogSink> copy = new ArrayList<>(configuredSinks);
        queue = q;
        sinks = copy;
        minLevel = config.minLevel;
        DebugMetrics.configure(true, DebugMetrics.DEFAULT_CAPACITY);
        dropped.set(0L);
        sinkErrors.set(0L);
        enabled = true;
        initialized = true;
        running = true;
        Thread t = new Thread(() -> runWorker(q, copy), "betterkb-log");
        t.setDaemon(true);
        worker = t;
        t.start();
    }

    public static void d(String tag, String message) { log(LogLevel.DEBUG, tag, message, null); }
    public static void d(String tag, String message, Throwable tr) { log(LogLevel.DEBUG, tag, message, tr); }
    public static void i(String tag, String message) { log(LogLevel.INFO, tag, message, null); }
    public static void i(String tag, String message, Throwable tr) { log(LogLevel.INFO, tag, message, tr); }
    public static void w(String tag, String message) { log(LogLevel.WARN, tag, message, null); }
    public static void w(String tag, String message, Throwable tr) { log(LogLevel.WARN, tag, message, tr); }
    public static void e(String tag, String message) { log(LogLevel.ERROR, tag, message, null); }
    public static void e(String tag, String message, Throwable tr) { log(LogLevel.ERROR, tag, message, tr); }
    public static void debug(String tag, String message) { d(tag, message); }
    public static void info(String tag, String message) { i(tag, message); }
    public static void warn(String tag, String message) { w(tag, message); }
    public static void error(String tag, String message) { e(tag, message); }
    public static void error(String tag, String message, Throwable tr) { e(tag, message, tr); }

    /** Session lifecycle / context marker (start, stop, ime attach, etc.). */
    public static void session(String message) {
        log(LogLevel.INFO, SESSION_TAG, message, null);
    }

    public static long droppedCount() {
        return dropped.get();
    }

    public static long sinkErrorCount() {
        return sinkErrors.get();
    }

    /** Enqueue a sync barrier and wait until the worker flushes all earlier events. */
    public static boolean flush(long timeoutMs) {
        if (!BuildConfig.DEBUG || !enabled) return false;
        ArrayBlockingQueue<LogEvent> q = queue;
        if (q == null) return false;
        long timeout = Math.max(1L, timeoutMs);
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeout);
        CountDownLatch latch = new CountDownLatch(1);
        LogEvent barrier = new LogEvent(System.currentTimeMillis(), LogLevel.DEBUG, "", "", latch::countDown);
        while (!q.offer(barrier)) {
            if (System.nanoTime() >= deadline) return false;
            try {
                Thread.sleep(2L);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        try {
            return latch.await(timeout, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Flush queued events and close sinks; used by tests and process teardown. */
    public static void shutdown() {
        Thread t;
        synchronized (LOCK) {
            if (!initialized) return;
            enqueue(new LogEvent(System.currentTimeMillis(), LogLevel.INFO, SESSION_TAG, "session.stop"));
            running = false;
            t = worker;
        }
        if (t != null && t != Thread.currentThread()) {
            try {
                t.join(1000L);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
        synchronized (LOCK) {
            initialized = false;
            enabled = false;
            queue = null;
            worker = null;
            sinks = new ArrayList<>();
            minLevel = LogLevel.DEBUG;
            DebugMetrics.configure(false, DebugMetrics.DEFAULT_CAPACITY);
        }
    }

    private static void log(LogLevel level, String tag, String message, Throwable tr) {
        if (!BuildConfig.DEBUG || !enabled) return;
        LogLevel lvl = level == null ? LogLevel.DEBUG : level;
        if (lvl.priority < minLevel.priority) return;
        String text = message == null ? "" : message;
        if (tr != null) {
            String stack = Log.getStackTraceString(tr);
            text = text.isEmpty() ? stack : text + "\n" + stack;
        }
        enqueue(new LogEvent(System.currentTimeMillis(), lvl, tag, text));
    }

    private static boolean enqueue(LogEvent event) {
        ArrayBlockingQueue<LogEvent> q = queue;
        if (q == null) return false;
        if (!q.offer(event)) {
            dropped.incrementAndGet();
            DebugMetrics.increment("logging.queue_dropped");
            return false;
        }
        return true;
    }

    private static void runWorker(ArrayBlockingQueue<LogEvent> q, List<LogSink> activeSinks) {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        } catch (RuntimeException ignored) {
        }
        List<LogEvent> batch = new ArrayList<>(64);
        List<Runnable> barriers = new ArrayList<>(2);
        while (running || !q.isEmpty()) {
            try {
                LogEvent first = q.poll(200L, TimeUnit.MILLISECONDS);
                if (first == null) continue;
                batch.add(first);
                q.drainTo(batch, 63);
                for (LogEvent event : batch) {
                    if (event.barrier != null) {
                        barriers.add(event.barrier);
                        continue;
                    }
                    for (LogSink sink : activeSinks) {
                        try {
                            sink.write(event);
                        } catch (Throwable ignored) {
                            sinkErrors.incrementAndGet();
                            DebugMetrics.increment("logging.sink_error");
                        }
                    }
                }
                batch.clear();
                for (LogSink sink : activeSinks) {
                    try {
                        sink.flush();
                    } catch (Throwable ignored) {
                        sinkErrors.incrementAndGet();
                        DebugMetrics.increment("logging.sink_error");
                    }
                }
                for (Runnable barrier : barriers) {
                    try {
                        barrier.run();
                    } catch (RuntimeException ignored) {
                    }
                }
                barriers.clear();
            } catch (InterruptedException ignored) {
            } catch (Throwable ignored) {
            }
        }
        for (LogSink sink : activeSinks) {
            try {
                sink.flush();
                sink.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static String buildSessionHeader(Context context, long nowMs) {
        StringBuilder sb = new StringBuilder();
        sb.append("session.start timestamp=").append(nowMs);
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            sb.append(" version=").append(quote(info.versionName));
            sb.append(" build=").append(info.getLongVersionCode());
        } catch (Exception ignored) {
        }
        sb.append(" model=").append(quote(Build.MANUFACTURER + " " + Build.MODEL));
        sb.append(" api=").append(Build.VERSION.SDK_INT);
        sb.append(" lang=").append(quote(Locale.getDefault().toLanguageTag()));
        try {
            SharedPreferences prefs = context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
            String uiLang = prefs.getString("language", "");
            if (!uiLang.isEmpty()) sb.append(" ui_lang=").append(quote(uiLang));
            String theme = prefs.getString("theme", "");
            if (!theme.isEmpty()) sb.append(" theme=").append(quote(theme));
            String size = prefs.getString("keyboard_size", "");
            if (!size.isEmpty()) sb.append(" layout=").append(quote(size));
            String oneHand = prefs.getString("one_handed_side", "");
            if (!oneHand.isEmpty()) sb.append(" one_handed=").append(quote(oneHand));
            String space = prefs.getString("space_label", "");
            if (!space.isEmpty()) sb.append(" space_label=").append(quote(space));
            sb.append(" boxed_keys=").append(prefs.getBoolean("boxed_keys", false));
        } catch (RuntimeException ignored) {
        }
        return sb.toString();
    }

    private static String quote(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ") + "\"";
    }
}
