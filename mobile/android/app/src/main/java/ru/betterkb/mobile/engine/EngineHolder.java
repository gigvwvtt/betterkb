package ru.betterkb.mobile.engine;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import ru.betterkb.mobile.BuildConfig;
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
    private static long generation = 0L;
    private static volatile DataProfile.Resolution resolution;

    private EngineHolder() {}

    private static void logProfile(DataProfile.Resolution res, String event) {
        if (!DebugLog.isEnabled()) return;
        String detail = res.detail.isEmpty() ? "" : " detail=" + res.detail;
        DebugLog.i("betterkb.profile", "ev=" + event
                + " profile=" + res.active
                + " requested=" + res.requested
                + " source=" + res.source
                + " fallback=" + res.fallback
                + " reason=" + res.reason
                + detail);
        DebugLog.session("profile." + event + " profile=" + res.active
                + " requested=" + res.requested
                + " source=" + res.source
                + " fallback=" + res.fallback
                + " reason=" + res.reason
                + detail);
        DebugMetrics.increment("data.profile." + res.active);
        if (res.fallback) DebugMetrics.increment("data.profile.fallback");
    }

    private static Engine create(Context app) {
        DebugLog.init(app);
        SharedPreferences prefs = app.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        long t0 = System.nanoTime();
        DataProfile.Resolution res = DataProfile.resolve(app, prefs);
        String lang = prefs.getString("language", "ru");
        Engine created = null;
        long tData = System.nanoTime();
        if (res.isPrivate()) {
            long tPrivate = System.nanoTime();
            try {
                created = new Engine(res.privateDir, lang);
            } catch (Throwable ex) {
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("exception.engine_private_init");
                    DebugLog.w("betterkb.profile", "ev=profile.private_init_failed", ex);
                }
                created = null;
            }
            tData = System.nanoTime();
            if (created == null || !created.isOpen()) {
                if (created != null) {
                    try {
                        created.close();
                    } catch (RuntimeException ignored) {
                    }
                }
                if (DebugLog.isEnabled()) {
                    DebugLog.w("betterkb.profile", "ev=profile.fallback requested=private profile=public"
                            + " reason=" + DataProfile.REASON_ENGINE_OPEN_FAILED
                            + " load_ms=" + ((System.nanoTime() - tPrivate) / 1_000_000L));
                }
                res = res.fallbackPublic(DataProfile.REASON_ENGINE_OPEN_FAILED, "dir=private");
                created = null;
            }
        }
        if (created == null && EngineData.stagesPublicFiles(res)) {
            File dataDirFile = new File(app.getFilesDir(), EngineData.PUBLIC_DIR);
            EngineStateFile.DataHints hints =
                    new EngineStateFile(new File(dataDirFile, "state.txt")).readDataHints();
            boolean contextModel = hints.contextModel == null || hints.contextModel;
            String dataDir = EngineData.ensureForStartup(app, lang, hints.language, contextModel);
            tData = System.nanoTime();
            created = new Engine(dataDir, lang, app);
        }
        resolution = res;
        logProfile(res, "resolve");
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
            DebugLog.d(DebugLog.PERF_TAG, "EngineHolder open " + openMs + "ms data=" + dataMs + "ms"
                    + " profile=" + res.active);
            DebugLog.session("engine.ready lang=" + created.lang()
                    + " mode=" + created.mode()
                    + " theme=" + created.theme().key
                    + " layout=" + created.layoutKey()
                    + " profile=" + res.active
                    + " flags=" + created.settings());
        }
        return created;
    }

    public static synchronized void prewarm(Context context) {
        if (engine != null && engine.isOpen()) return;
        if (loading) return;
        loading = true;
        final long gen = generation;
        final Context app = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        Thread loader = new Thread(() -> {
            Engine built = null;
            try {
                built = create(app);
            } catch (Throwable ex) {
                if (DebugLog.isEnabled()) DebugMetrics.increment("exception.engine_init");
                DebugLog.e("betterkb", "engine init failed", ex);
            }
            List<Listener> ready = null;
            Engine stale = null;
            synchronized (EngineHolder.class) {
                if (gen == generation) {
                    if (built != null && built.isOpen()) engine = built;
                    loading = false;
                    ready = new ArrayList<>(listeners);
                    listeners.clear();
                    EngineHolder.class.notifyAll();
                } else {
                    stale = built;
                }
            }
            if (stale != null) {
                try {
                    stale.close();
                } catch (RuntimeException ignored) {
                }
            }
            if (ready != null && !ready.isEmpty()) {
                final Engine delivered = (built != null && built.isOpen()) ? built : null;
                final List<Listener> targets = ready;
                MAIN.post(() -> {
                    for (Listener listener : targets) listener.onEngineReady(delivered);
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

    public static synchronized DataProfile.Resolution activeResolution(Context context) {
        DataProfile.Resolution current = resolution;
        if (current != null) return current;
        current = DataProfile.resolve(context);
        resolution = current;
        return current;
    }

    /**
     * Debug-only profile switch: persists the requested profile, closes the old
     * engine cleanly (flushing state) and starts a fresh load. Release builds
     * ignore this call and always resolve to the public pack.
     */
    public static DataProfile.Resolution switchProfile(Context context, String requested) {
        Context app = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        if (!BuildConfig.DEBUG) {
            return DataProfile.resolve(app);
        }
        String normalized = DataProfile.normalize(requested);
        if (normalized == null) normalized = DataProfile.PUBLIC;
        DataProfile.clearProcessOverride();
        DataProfile.persistRequested(app, normalized);
        Engine old;
        synchronized (EngineHolder.class) {
            old = engine;
            engine = null;
            generation++;
            loading = false;
            listeners.clear();
        }
        if (old != null) {
            try {
                old.close();
            } catch (RuntimeException ex) {
                if (DebugLog.isEnabled()) DebugLog.w("betterkb.profile", "ev=profile.close_failed", ex);
            }
        }
        DataProfile.Resolution target = DataProfile.resolve(app);
        resolution = target;
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("data.profile.switch");
            DebugLog.i("betterkb.profile", "ev=profile.switch requested=" + normalized
                    + " profile=" + target.active
                    + " source=" + target.source
                    + " fallback=" + target.fallback
                    + " reason=" + target.reason
                    + (target.detail.isEmpty() ? "" : " detail=" + target.detail));
        }
        prewarm(app);
        return target;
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
