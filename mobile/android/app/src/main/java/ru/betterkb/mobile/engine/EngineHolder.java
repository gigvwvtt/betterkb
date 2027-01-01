package ru.betterkb.mobile.engine;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.theme.ThemeResolver;

/** Process-wide shared Blood engine so IME, activity and settings load data once. */
public final class EngineHolder {
    public interface Listener {
        void onEngineReady(Engine engine);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Listener> listeners = new ArrayList<>();
    private static Engine engine;
    private static boolean loading;

    private EngineHolder() {}

    private static Engine create(Context app) {
        DebugLog.init(app);
        SharedPreferences prefs = app.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        long t0 = System.nanoTime();
        String dataDir = EngineData.ensure(app);
        long tData = System.nanoTime();
        Engine created = new Engine(dataDir, prefs.getString("language", "ru"));
        String savedTheme = prefs.getString("theme", "");
        String resolvedTheme = ThemeResolver.resolveRequestedKey(savedTheme,
                ThemeResolver.isNightMode(app.getResources().getConfiguration().uiMode));
        String savedLang = prefs.getString("language", "");
        // Product requirement: auto-capitalization is off by default; apply the
        // one-time migration here so Settings before first IME attach agree.
        // Persist both the flag and engine state synchronously before returning
        // so a fast force-stop right after first launch cannot replay the old default.
        boolean migrateAutoCaps = !prefs.getBoolean("auto_caps_off_v1", false);
        created.applyStartupPreferences(resolvedTheme, savedLang, migrateAutoCaps);
        if (migrateAutoCaps) {
            prefs.edit().putBoolean("auto_caps_off_v1", true).commit();
            created.flushState();
        }
        if (DebugLog.isEnabled()) {
            long openMs = (System.nanoTime() - t0) / 1_000_000L;
            long dataMs = (tData - t0) / 1_000_000L;
            DebugMetrics.observe("engine.cold_data_ms", dataMs);
            DebugMetrics.observe("engine.cold_open_ms", openMs);
            DebugLog.d(DebugLog.PERF_TAG, "EngineHolder open " + openMs + "ms data=" + dataMs + "ms");
            DebugLog.session("engine.ready lang=" + created.lang()
                    + " mode=" + created.mode()
                    + " theme=" + created.theme().key
                    + " layout=" + created.layoutKey()
                    + " flags=" + created.settings());
        }
        return created;
    }

    public static synchronized void prewarm(Context context) {
        if (engine != null && engine.isOpen()) return;
        if (loading) return;
        loading = true;
        final Context app = context.getApplicationContext();
        Thread loader = new Thread(() -> {
            Engine built = null;
            try {
                built = create(app);
            } catch (Throwable ex) {
                if (DebugLog.isEnabled()) DebugMetrics.increment("exception.engine_init");
                DebugLog.e("betterkb", "engine init failed", ex);
            }
            List<Listener> ready;
            synchronized (EngineHolder.class) {
                if (built != null && built.isOpen()) engine = built;
                loading = false;
                ready = new ArrayList<>(listeners);
                listeners.clear();
                EngineHolder.class.notifyAll();
            }
            if (!ready.isEmpty()) {
                final Engine delivered = (built != null && built.isOpen()) ? built : null;
                MAIN.post(() -> {
                    for (Listener listener : ready) listener.onEngineReady(delivered);
                });
            }
        }, "betterkb-init");
        loader.setDaemon(true);
        loader.start();
    }

    public static void whenReady(Context context, Listener listener) {
        Engine ready;
        synchronized (EngineHolder.class) {
            if (engine != null && engine.isOpen()) {
                ready = engine;
            } else {
                listeners.add(listener);
                prewarm(context);
                return;
            }
        }
        MAIN.post(() -> listener.onEngineReady(ready));
    }

    public static synchronized Engine peek() {
        return engine != null && engine.isOpen() ? engine : null;
    }

    public static synchronized Engine get(Context context) {
        if (engine != null && engine.isOpen()) return engine;
        prewarm(context);
        boolean interrupted = false;
        while (loading) {
            try {
                EngineHolder.class.wait();
            } catch (InterruptedException ex) {
                interrupted = true;
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
        if (engine != null && engine.isOpen()) return engine;
        engine = create(context.getApplicationContext());
        return engine;
    }
}
