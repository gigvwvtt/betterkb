package ru.betterkb.mobile.engine;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.settings.AutocorrectFeatureSettings;
import ru.betterkb.mobile.settings.AutocorrectRuntimeSettings;
import ru.betterkb.mobile.settings.FeaturePolicy;
import ru.betterkb.mobile.settings.TunerStatus;
import ru.betterkb.mobile.settings.TuningCatalog;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;

/** Parsed view of the Blood keyboard engine state and layout. */
public final class Engine implements AutoCloseable {
    public static final class Key {
        public String label = "";
        public String labelLower = "";
        public String labelUpper = "";
        public String hint = "";
        public float x, y, w, h;
        public int kind;
    }

    public static final class Layout {
        public String id = "";
        public float width = 1000f;
        public float height = 480f;
        public final List<Key> keys = new ArrayList<>();
    }

    public static final class Theme {
        // Unparsed sentinel: empty key cannot collide with a real theme key,
        // and the fallback colors match the Blood Fresh light palette.
        public String key = "";
        public String name = "Fresh";
        public boolean dark = false;
        public int bg1 = 0xFFF8FAFC, bg2 = 0xFFF8FAFC, bg3 = 0xFFF8FAFC;
        public int keyBg = 0xFFE3EFEF, keyFg = 0xFF1F2937;
        public int buttonBg = 0xFFD7E9E8, buttonFg = 0xFF1F2937;
        public int actionBg = 0xFF0F766E, actionFg = 0xFFFFFFFF;
        public int spaceBg = 0xFFD7E9E8, spaceFg = 0xFF1F2937;
        public int suggestionFg = 0xFF4B5563, selectedFg = 0xFF0F766E;
        public int swipe = 0xFF14B8A6;
        public int hoverBg = 0xFFD7E9E8, hoverFg = 0xFF1F2937;
        public String style = "solid";
        public String extra = "";
        public String color = "light";
        public String backgroundImage = "";
        public String preview = "";
        public boolean prefersNoSpaceShape = false;
        public String companion = "";
        public boolean companionIsDark = false;

        public static Theme fromJson(JSONObject t) {
            Theme nt = new Theme();
            nt.key = t.optString("key", "");
            nt.name = t.optString("name", nt.key.isEmpty() ? "Fresh" : nt.key);
            nt.dark = t.optBoolean("dark", false);
            nt.bg1 = color(t.optString("bg1"), 0xFFF8FAFC);
            nt.bg2 = color(t.optString("bg2"), nt.bg1);
            nt.bg3 = color(t.optString("bg3"), nt.bg2);
            nt.keyBg = color(t.optString("key_bg"), 0xFFE3EFEF);
            nt.keyFg = color(t.optString("key_fg"), 0xFF1F2937);
            nt.buttonBg = color(t.optString("button_bg"), 0xFFD7E9E8);
            nt.buttonFg = color(t.optString("button_fg"), 0xFF1F2937);
            nt.actionBg = color(t.optString("action_bg"), 0xFF0F766E);
            nt.actionFg = color(t.optString("action_fg"), 0xFFFFFFFF);
            nt.spaceBg = color(t.optString("space_bg"), 0xFFD7E9E8);
            nt.spaceFg = color(t.optString("space_fg"), 0xFF1F2937);
            nt.suggestionFg = color(t.optString("suggestion_fg"), 0xFF4B5563);
            nt.selectedFg = color(t.optString("selected_fg"), 0xFF0F766E);
            nt.swipe = color(t.optString("swipe"), 0xFF14B8A6);
            nt.hoverBg = color(t.optString("hover_bg"), 0xFFD7E9E8);
            nt.hoverFg = color(t.optString("hover_fg"), 0xFF1F2937);
            nt.style = t.optString("style", "solid");
            nt.extra = t.optString("extra", "");
            nt.color = t.optString("color", "");
            nt.backgroundImage = t.optString("background_image", "");
            nt.preview = t.optString("preview", "");
            nt.prefersNoSpaceShape = t.optBoolean("prefers_no_space_shape", false);
            nt.companion = t.optString("companion", "");
            nt.companionIsDark = t.optBoolean("companion_is_dark", false);
            return nt;
        }
    }

    public static final class ClipboardEntry {
        public final String text;
        public final long time;
        public final boolean pinned;

        public ClipboardEntry(String text, long time, boolean pinned) {
            this.text = text == null ? "" : text;
            this.time = time;
            this.pinned = pinned;
        }
    }

    public static final class LauncherApp {
        public String component = "";
        public String label = "";
        public boolean floating = false;
    }

    private volatile NativeEngine nativeEngine;
    private final String dataDir;
    private final Context appContext;
    private final EngineState state = new EngineState();
    private TuningCatalog tuningCatalogCache;
    private final EngineStateFile stateFile;
    private final Object saveLock = new Object();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean dirty = false;
    private volatile boolean candidateDirty = false;
    private final List<Runnable> onCandidatesRefreshed = new ArrayList<>();
    private Runnable pendingCandidates;
    private final SuggestionRefreshGate refreshGate = new SuggestionRefreshGate();
    private final AtomicInteger inputGen = new AtomicInteger();
    private final AtomicLong warmupGen = new AtomicLong();
    public interface SwipeCallback {
        void onSwipeResult(boolean handled);
    }

    private long lastInputNanos = 0L;

    private static Thread workerThread(String name, Runnable r) {
        Thread t = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            r.run();
        }, name);
        t.setDaemon(true);
        return t;
    }

    private final ExecutorService candidateExecutor = Executors.newSingleThreadExecutor(
            r -> workerThread("betterkb-candidates", r));
    private final ExecutorService swipeExecutor = Executors.newSingleThreadExecutor(
            r -> workerThread("betterkb-swipe", r));
    private volatile Future<?> pendingSwipe;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(
            r -> workerThread("betterkb-io", r));
    private final Runnable saveTask = () -> {
        if (dirty) {
            dirty = false;
            try {
                ioExecutor.execute(this::saveStateNow);
            } catch (RuntimeException ignored) {
            }
        }
    };
    private final Runnable candidateTask;

    public Engine(String dataDir, String language) {
        this(dataDir, language, null);
    }

    Engine(String dataDir, String language, Context context) {
        this.dataDir = dataDir;
        Context app = context == null ? null : context.getApplicationContext();
        this.appContext = app != null ? app : context;
        stateFile = new EngineStateFile(new File(dataDir, "state.txt"));
        long tLib0 = System.nanoTime();
        NativeEngine.prepare();
        long tLib1 = System.nanoTime();
        long t0 = System.nanoTime();
        nativeEngine = new NativeEngine(dataDir, language);
        if (DebugLog.isEnabled()) nativeEngine.setLog("debug", 1024);
        candidateTask = () -> {
            pendingCandidates = null;
            if (!nativeEngine.isOpen()) return;
            final int seq = refreshGate.current();
            candidateExecutor.execute(() -> {
                if (!refreshGate.isCurrent(seq)) return;
                long start = System.nanoTime();
                nativeEngine.refreshCandidates();
                long nativeMs = (System.nanoTime() - start) / 1_000_000L;
                if (!refreshGate.isCurrent(seq)) return;
                candidateDirty = false;
                mainHandler.post(() -> {
                    if (!refreshGate.isCurrent(seq)) return;
                    long r0 = System.nanoTime();
                    refreshFast();
                    long refreshMs = (System.nanoTime() - r0) / 1_000_000L;
                    if (DebugLog.isEnabled()) {
                        DebugLog.d(DebugLog.PERF_TAG, "candidates bg=" + nativeMs + "ms refresh=" + refreshMs + "ms "
                                + state.perf + " expanded=" + state.candidatesExpanded
                                + " count=" + state.candidates.size()
                                + " [" + String.join(",", state.candidates) + "]");
                    }
                    notifyCandidatesRefreshed();
                });
            });
        };
        long t1 = System.nanoTime();
        if (nativeEngine.isOpen()) {
            loadStateFile();
            if (!FeaturePolicy.allowAutocorrectExperiments(BuildConfig.DEBUG)) {
                nativeEngine.applyAutocorrectProfile(AutocorrectFeatureSettings.PROFILE_BALANCED);
                nativeEngine.resetAutocorrectRuntime();
            }
            long t2 = System.nanoTime();
            refresh();
            long t3 = System.nanoTime();
            if (DebugLog.isEnabled()) {
                long libMs = NativeEngine.loadMs();
                long libWaitMs = (tLib1 - tLib0) / 1_000_000L;
                long nativeMs = (t1 - t0) / 1_000_000L;
                long stateMs = (t2 - t1) / 1_000_000L;
                long refreshMs = (t3 - t2) / 1_000_000L;
                DebugMetrics.observe("engine.init_library_ms", libMs);
                DebugMetrics.observe("engine.init_library_wait_ms", libWaitMs);
                DebugMetrics.observe("engine.init_native_ms", nativeMs);
                DebugMetrics.observe("engine.init_state_ms", stateMs);
                DebugMetrics.observe("engine.init_refresh_ms", refreshMs);
                DebugMetrics.observe("engine.init_total_ms",
                        libMs + nativeMs + stateMs + refreshMs);
                DebugLog.d(DebugLog.PERF_TAG, "engine init native=" + nativeMs
                        + "ms state=" + stateMs
                        + "ms refresh=" + refreshMs + "ms lib=" + libMs
                        + "ms lib_wait=" + libWaitMs + "ms");
            }
            candidateExecutor.execute(() -> {
                if (nativeEngine.isOpen()) nativeEngine.fastStateJson();
            });
            swipeExecutor.execute(() -> {
                if (nativeEngine.isOpen()) nativeEngine.fastStateJson();
            });
            if (appContext == null) {
                scheduleContextModelWarmup(state.lang == null || state.lang.isEmpty()
                        ? language : state.lang);
            }
        }
    }

    void startContextModelWarmup(String language) {
        scheduleContextModelWarmup(language);
    }

    private boolean stagesPublicData() {
        if (appContext == null || dataDir == null) return false;
        return dataDir.equals(EngineData.publicDir(appContext).getAbsolutePath());
    }

    private void scheduleContextModelWarmup(String language) {
        if (!contextModelEnabled()) return;
        final long gen = warmupGen.incrementAndGet();
        final String active = EngineData.runtimeLanguage(language);
        workerThread("betterkb-q6", () -> {
            if (gen != warmupGen.get() || !nativeEngine.isOpen()) return;
            long t0 = System.nanoTime();
            if (stagesPublicData()) {
                try {
                    EngineData.ensureForStartupQ6(appContext, active);
                } catch (RuntimeException ex) {
                    logDataBlocked("startup_q6");
                    drainCoreLog();
                    return;
                }
            }
            if (gen != warmupGen.get() || !nativeEngine.isOpen()) return;
            boolean ok = nativeEngine.ensureQ6();
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            if (DebugLog.isEnabled()) {
                DebugMetrics.observe("engine.init_q6_ms", ms);
                DebugMetrics.increment(ok ? "engine.init_q6.loaded" : "engine.init_q6.unavailable");
                DebugLog.d(DebugLog.PERF_TAG, "engine q6 load active=" + active
                        + " ms=" + ms + " result=" + (ok ? "loaded" : "unavailable"));
            }
            drainCoreLog();
        }).start();
    }

    private void loadStateFile() {
        String saved = stateFile.read();
        if (saved != null) nativeEngine.importState(saved);
    }

    private void scheduleSave() {
        dirty = true;
        mainHandler.removeCallbacks(saveTask);
        mainHandler.postDelayed(saveTask, 700);
    }

    public void flushState() {
        mainHandler.removeCallbacks(saveTask);
        boolean need = dirty || !stateFile.exists();
        dirty = false;
        if (!need || !nativeEngine.isOpen()) return;
        try {
            ioExecutor.submit(this::saveStateNow).get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            saveStateNow();
        } catch (Exception ex) {
            saveStateNow();
        }
    }

    /** Schedules the same state save without blocking the caller thread. */
    public void flushStateAsync() {
        if (!dirty && stateFile.exists()) return;
        dirty = false;
        if (!nativeEngine.isOpen()) return;
        try {
            ioExecutor.execute(this::saveStateNow);
        } catch (RuntimeException ignored) {
        }
    }

    private void saveStateNow() {
        synchronized (saveLock) {
            if (!nativeEngine.isOpen()) return;
            long t0 = System.nanoTime();
            String state = nativeEngine.exportState();
            if (state == null || state.isEmpty()) return;
            boolean wrote = stateFile.write(state);
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            if (DebugLog.isEnabled()) {
                DebugMetrics.observe("engine.save_ms", ms);
                if (!wrote) DebugMetrics.increment("storage.state_write_fail");
                if (ms >= 4) {
                    DebugLog.d(DebugLog.PERF_TAG, "saveState " + state.length() + " chars " + ms + "ms");
                }
                if (!wrote) {
                    DebugLog.w(DebugLog.PERF_TAG, "ev=storage.state_write_fail chars=" + state.length() + " ms=" + ms);
                }
            }
        }
    }

    private void drainCoreLog() {
        if (!DebugLog.isEnabled() || !nativeEngine.isOpen()) return;
        if (nativeEngine.logPending() == 0L) return;
        String text = nativeEngine.drainLog();
        if (text.isEmpty()) return;
        int start = 0;
        int n = text.length();
        while (start < n) {
            int end = text.indexOf('\n', start);
            if (end < 0) end = n;
            if (end > start) DebugLog.d("betterkb.core", text.substring(start, end));
            start = end + 1;
        }
    }

    public boolean isOpen() {
        return nativeEngine.isOpen();
    }

    /** Core structured metric snapshot for the debug-only export path. */
    public String metricsSnapshot() {
        if (!DebugLog.isEnabled() || !nativeEngine.isOpen()) return "";
        return nativeEngine.metricsSnapshot();
    }

    /**
     * Releases transient native undo/gesture history, inactive language/model
     * caches and the Java theme catalog on memory pressure. Active language
     * resources, user words, learned state and text stay intact.
     */
    public synchronized void trimMemory() {
        if (!nativeEngine.isOpen()) return;
        long t0 = System.nanoTime();
        nativeEngine.trimMemory();
        state.clearThemes();
        if (DebugLog.isEnabled()) {
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            DebugMetrics.increment("engine.trim_memory");
            DebugMetrics.observe("engine.trim_ms", ms);
            DebugLog.d(DebugLog.PERF_TAG, "engine trim active="
                    + (state.lang == null ? "" : state.lang) + " ms=" + ms);
        }
    }

    public void reloadState() {
        if (!nativeEngine.isOpen()) return;
        loadStateFile();
        if (!FeaturePolicy.allowAutocorrectExperiments(BuildConfig.DEBUG)) {
            nativeEngine.resetAutocorrectRuntime();
        }
        refresh();
    }

    public void close() {
        refreshGate.advance();
        warmupGen.incrementAndGet();
        if (pendingCandidates != null) {
            mainHandler.removeCallbacks(pendingCandidates);
            pendingCandidates = null;
        }
        candidateDirty = false;
        inputGen.incrementAndGet();
        candidateExecutor.shutdownNow();
        swipeExecutor.shutdownNow();
        flushState();
        ioExecutor.shutdownNow();
        nativeEngine.close();
    }

    public void refresh() {
        if (!nativeEngine.isOpen()) return;
        long t0 = System.nanoTime();
        String json = nativeEngine.stateJson();
        if (json == null || json.isEmpty()) return;
        final int jsonLen = json.length();
        state.applyFull(json, nativeEngine);
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        if (DebugLog.isEnabled() && ms >= 3) {
            DebugLog.d(DebugLog.PERF_TAG, "refresh " + jsonLen + " chars " + ms + "ms");
        }
        drainCoreLog();
    }

    private static int color(String s, int fallback) {
        if (s == null || s.isEmpty()) return fallback;
        String v = s.trim();
        if (!v.startsWith("#")) return fallback;
        try {
            String hex = v.substring(1);
            StringBuilder expanded = new StringBuilder();
            if (hex.length() == 3 || hex.length() == 4) {
                for (int i = 0; i < hex.length(); i++) {
                    expanded.append(hex.charAt(i)).append(hex.charAt(i));
                }
                hex = expanded.toString();
            }
            if (hex.length() == 6) hex = "ff" + hex;
            if (hex.length() != 8) return fallback;
            return (int) Long.parseLong(hex, 16);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public String text() { return state.text; }
    public String lang() { return state.lang; }
    public String mode() { return state.mode; }
    public String layoutKey() { return state.layoutKey; }
    public String shift() { return state.shift; }
    public boolean shiftActive() { return !"off".equals(state.shift); }
    public int selStart() { return state.selStart; }
    public int selEnd() { return state.selEnd; }
    public boolean allowSwipe() { return state.allowSwipe; }
    public boolean phonetic() { return state.phonetic; }
    public List<String> candidates() { return state.candidates; }
    public boolean candidatesExpanded() { return state.candidatesExpanded; }
    public List<String> clipboard() { return state.clipboard; }
    public List<ClipboardEntry> clipboardEntries() { return state.clipboardEntries; }
    public List<String> userWords() { return state.userWords; }
    public List<String> learnedWords() { return state.learnedWords; }
    public List<String> blockedWords() { return state.blockedWords; }
    public List<String> extensions() { return state.extensions; }
    public List<LauncherApp> launcher() { return state.launcher; }
    public Map<String, Boolean> settings() { return state.settings; }
    public boolean flag(String key) { return Boolean.TRUE.equals(state.settings.get(key)); }
    public boolean incognito() { return state.incognito; }
    public Map<String, Double> tuningValues() { return state.tuningValues; }
    public String tuningPreset() { return state.tuningPreset; }
    public TunerStatus tunerStatus() { return state.tuner; }

    public boolean autocorrectFeatureEnabled(String key) {
        Boolean value = state.tuningFeatures.get(key);
        return value != null ? value : AutocorrectFeatureSettings.defaultEnabled(key);
    }

    public String autocorrectFeatureProfile() {
        return state.autocorrectFeatureProfile.isEmpty()
                ? AutocorrectFeatureSettings.PROFILE_BALANCED
                : state.autocorrectFeatureProfile;
    }

    public String autocorrectScoringMode() {
        return AutocorrectRuntimeSettings.normalizeMode(state.autocorrectScoringMode);
    }

    public String autocorrectScoringVariant() {
        return AutocorrectRuntimeSettings.normalizeVariant(state.autocorrectScoringVariant);
    }

    public String autocorrectGuard() {
        return AutocorrectRuntimeSettings.normalizeGuard(state.autocorrectGuard);
    }

    /** Typed numeric tuning parameters with labels, units, defaults and bounds. */
    public synchronized List<TuningParam> tuningCatalog() {
        if (tuningCatalogCache == null && nativeEngine.isOpen()) {
            tuningCatalogCache = TuningCatalog.parse(nativeEngine.tuningCatalog());
        }
        if (tuningCatalogCache == null) return Collections.emptyList();
        return tuningCatalogCache.parameters();
    }

    public synchronized TuningParam tuningParam(String key) {
        tuningCatalog();
        return tuningCatalogCache == null ? null : tuningCatalogCache.param(key);
    }

    /** Current value for a tuning key, falling back to its catalog default. */
    public Double tuningValue(String key) {
        if (key == null) return null;
        Double current = state.tuningValues.get(key);
        if (current != null) return current;
        TuningParam param = tuningParam(key);
        return param == null ? null : param.defaultValue;
    }
    public String systemClipboard() { return state.systemClipboard; }
    public Theme theme() { return state.theme; }
    public Layout layout() { return state.layout; }

    public List<Theme> themes() {
        if (!state.themesLoaded && nativeEngine.isOpen()) {
            state.themes.clear();
            try {
                JSONArray arr = new JSONArray(nativeEngine.themesJson());
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) state.themes.add(Theme.fromJson(o));
                }
                state.themesLoaded = !state.themes.isEmpty();
            } catch (JSONException ignored) {
            }
        }
        return state.themes;
    }

    private void act() {
        refresh();
        scheduleSave();
    }

    private void actFast() {
        refreshFast();
        scheduleSave();
    }

    private void actFastNoSave() {
        refreshFast();
    }

    private void actNoSave() {
        refresh();
    }

    /** Applies a native UTF-16 prefix delta; returns null when the base text mismatches. */
    static String applyTextDelta(String oldText, int prefix, int oldLen, String suffix) {
        return EngineDelta.applyTextDelta(oldText, prefix, oldLen, suffix);
    }

    private void refreshFast() {
        if (!nativeEngine.isOpen()) return;
        long t0 = System.nanoTime();
        String json = nativeEngine.fastStateDeltaJson();
        if (json == null || json.isEmpty()) return;
        final int jsonLen = json.length();
        if (!state.applyFast(json, nativeEngine)) {
            refresh();
            return;
        }
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        if (DebugLog.isEnabled() && ms >= 3) {
            DebugLog.d(DebugLog.PERF_TAG, "refreshFast " + jsonLen + " chars " + ms + "ms");
        }
        drainCoreLog();
    }

    public boolean hasContextFix() {
        return !state.contextFixOld.isEmpty() && !state.contextFixNew.isEmpty();
    }

    public String contextFixOld() { return state.contextFixOld; }
    public String contextFixNew() { return state.contextFixNew; }

    public synchronized boolean acceptContextFix() {
        if (!nativeEngine.isOpen()) return false;
        boolean ok = nativeEngine.acceptContextFix();
        if (ok) act();
        return ok;
    }

    public void addOnCandidatesRefreshed(Runnable listener) {
        if (listener != null && !onCandidatesRefreshed.contains(listener)) {
            onCandidatesRefreshed.add(listener);
        }
    }

    public void removeOnCandidatesRefreshed(Runnable listener) {
        onCandidatesRefreshed.remove(listener);
    }

    private void notifyCandidatesRefreshed() {
        if (onCandidatesRefreshed.isEmpty()) return;
        for (Runnable listener : new ArrayList<>(onCandidatesRefreshed)) {
            listener.run();
        }
    }

    private void scheduleCandidateRefresh(boolean commit) {
        if (pendingCandidates != null) mainHandler.removeCallbacks(pendingCandidates);
        long now = System.nanoTime();
        long gap = lastInputNanos == 0L ? 0L : now - lastInputNanos;
        lastInputNanos = now;
        long delay = CandidateRefreshPolicy.delayMs(gap, commit);
        refreshGate.advance();
        candidateDirty = true;
        pendingCandidates = candidateTask;
        mainHandler.postDelayed(candidateTask, delay);
    }

    private void flushCandidateRefresh() {
        if (pendingCandidates != null) {
            mainHandler.removeCallbacks(pendingCandidates);
            pendingCandidates = null;
        }
        refreshGate.advance();
        if (!candidateDirty || !nativeEngine.isOpen()) return;
        candidateDirty = false;
        nativeEngine.refreshCandidates();
        refreshFast();
    }

    private void invalidateSuggestionWork() {
        bumpInput();
        if (pendingCandidates != null) {
            mainHandler.removeCallbacks(pendingCandidates);
            pendingCandidates = null;
        }
        refreshGate.advance();
        candidateDirty = false;
    }

    private int bumpInput() {
        return inputGen.incrementAndGet();
    }

    public boolean tap(String label) {
        return tapInternal(label, 0, 0);
    }

    public boolean tapAt(String label, double dx, double dy) {
        return tapInternal(label, dx, dy);
    }

    /** One-shot value insertion from a modifier slide gesture. */
    public boolean slideTap(String label, boolean fromShift) {
        bumpInput();
        long t0 = System.nanoTime();
        boolean r = nativeEngine.slideTap(label, fromShift);
        long t1 = System.nanoTime();
        if (r) actFast();
        if (r) scheduleCandidateRefresh(CandidateRefreshPolicy.isCommitLabel(label));
        long t2 = System.nanoTime();
        long nativeMs = (t1 - t0) / 1_000_000L;
        long actMs = (t2 - t1) / 1_000_000L;
        if (DebugLog.isEnabled() && nativeMs + actMs >= 3) {
            DebugLog.d(DebugLog.PERF_TAG, "engine.slideTap=" + label + " shift=" + fromShift
                    + " native=" + nativeMs + "ms act=" + actMs + "ms");
        }
        return r;
    }

    private boolean tapInternal(String label, double dx, double dy) {
        bumpInput();
        long t0 = System.nanoTime();
        boolean r = nativeEngine.tapDeferred(label, dx, dy);
        long t1 = System.nanoTime();
        if (r) actFast();
        if (r) scheduleCandidateRefresh(CandidateRefreshPolicy.isCommitLabel(label));
        long t2 = System.nanoTime();
        long nativeMs = (t1 - t0) / 1_000_000L;
        long actMs = (t2 - t1) / 1_000_000L;
        if (DebugLog.isEnabled() && nativeMs + actMs >= 3) {
            DebugLog.d(DebugLog.PERF_TAG, "engine.tap=" + label + " native=" + nativeMs + "ms act=" + actMs + "ms");
        }
        return r;
    }

    /** Applies persisted UI preferences in one native batch and a single refresh. */
    boolean applyStartupPreferences(String theme, String language, boolean disableAutoCaps) {
        if (!nativeEngine.isOpen()) return false;
        boolean changed = false;
        if (theme != null && !theme.isEmpty() && !theme.equals(state.theme.key)) {
            changed |= nativeEngine.setTheme(theme);
        }
        if (language != null && !language.isEmpty() && !language.equals(state.lang)) {
            if (ensureLanguageData(language, contextModelEnabled())) {
                bumpInput();
                boolean switched = nativeEngine.setLanguage(language);
                changed |= switched;
                if (switched) warmupGen.incrementAndGet();
            }
        }
        if (disableAutoCaps && !Boolean.FALSE.equals(state.settings.get("autoCapsBox"))) {
            changed |= nativeEngine.setSetting("autoCapsBox", false);
        }
        if (changed) act();
        return changed;
    }

    /** Commit the current word on Enter and insert a newline. */
    public boolean enterNewline() {
        return enterInternal(true);
    }

    /** Commit the current word on Enter without inserting a newline. */
    public boolean enterAction() {
        return enterInternal(false);
    }

    private boolean enterInternal(boolean newline) {
        bumpInput();
        long t0 = System.nanoTime();
        boolean r = newline ? nativeEngine.enterNewline() : nativeEngine.enterAction();
        long t1 = System.nanoTime();
        if (r) actFast();
        if (r) scheduleCandidateRefresh(true);
        long t2 = System.nanoTime();
        if (DebugLog.isEnabled()) {
            long nativeMs = (t1 - t0) / 1_000_000L;
            long actMs = (t2 - t1) / 1_000_000L;
            if (nativeMs + actMs >= 3) {
                DebugLog.d(DebugLog.PERF_TAG, "engine.enter"
                        + (newline ? "Newline" : "Action")
                        + " ok=" + r + " native=" + nativeMs + "ms act=" + actMs + "ms");
            }
        }
        return r;
    }

    public boolean swipe(double[] xs, double[] ys, long durationMs) {
        bumpInput();
        boolean r = nativeEngine.swipe(xs, ys, durationMs);
        if (r) actFast();
        return r;
    }

    public boolean deleteWord() {
        bumpInput();
        boolean r = nativeEngine.deleteWord();
        if (r) actFast();
        return r;
    }

    public boolean sideFlick(boolean left) {
        bumpInput();
        boolean r = nativeEngine.sideFlick(left);
        if (r) actFast();
        return r;
    }

    public void swipeAsync(double[] xs, double[] ys, long durationMs, SwipeCallback callback) {
        final int seq = bumpInput();
        final double[] xx = xs.clone();
        final double[] yy = ys.clone();
        pendingSwipe = swipeExecutor.submit(() -> {
            if (seq != inputGen.get()) return;
            long t0 = System.nanoTime();
            boolean ok = nativeEngine.isOpen() && nativeEngine.swipe(xx, yy, durationMs);
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            mainHandler.post(() -> {
                if (seq != inputGen.get()) {
                    if (DebugLog.isEnabled()) {
                        DebugLog.d(DebugLog.PERF_TAG, "swipe match stale " + ms + "ms");
                    }
                    return;
                }
                if (ok) {
                    refreshFast();
                    scheduleSave();
                } else {
                    drainCoreLog();
                }
                if (callback != null) callback.onSwipeResult(ok);
                if (DebugLog.isEnabled()) {
                    DebugLog.d(DebugLog.PERF_TAG, "swipe match ok=" + ok + " " + ms + "ms");
                }
            });
        });
    }

    public boolean choose(int index) {
        bumpInput();
        flushCandidateRefresh();
        boolean r = nativeEngine.choose(index);
        if (r) actFast();
        return r;
    }

    public boolean chooseText(String text) {
        bumpInput();
        flushCandidateRefresh();
        boolean r = nativeEngine.chooseText(text);
        if (r) actFast();
        return r;
    }

    /** Lazy expansion of the prediction list to the full 20 on candidate interaction. */
    public boolean expandCandidates() {
        bumpInput();
        flushCandidateRefresh();
        if (!nativeEngine.isOpen()) return false;
        long t0 = System.nanoTime();
        if (!nativeEngine.expandCandidates()) return false;
        refreshFast();
        if (DebugLog.isEnabled()) {
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            DebugMetrics.increment("candidate.expand");
            DebugMetrics.observe("candidate.expand_ms", ms);
            DebugLog.d(DebugLog.PERF_TAG, "candidates expand " + ms + "ms count="
                    + state.candidates.size() + " " + state.perf);
        }
        notifyCandidatesRefreshed();
        return true;
    }

    public boolean cycle(int delta) {
        bumpInput();
        flushCandidateRefresh();
        boolean r = nativeEngine.cycle(delta);
        if (r) actFast();
        return r;
    }

    /** Swipe-up dictionary toggle for an explicit word. */
    public int toggleUserWord(String word) {
        bumpInput();
        flushCandidateRefresh();
        int r = nativeEngine.toggleWord(word);
        if (r != 0) act();
        return r;
    }

    /** Swipe-up dictionary toggle for the word before the cursor. */
    public int toggleCurrentWord() {
        bumpInput();
        flushCandidateRefresh();
        int r = nativeEngine.toggleCurrentWord();
        if (r != 0) act();
        return r;
    }

    /** Candidate-row swipe-up toggle; 0 means fall back to cycling. */
    public int toggleCandidateWord() {
        bumpInput();
        flushCandidateRefresh();
        int r = nativeEngine.toggleCandidateWord();
        if (r != 0) act();
        return r;
    }

    public boolean revert() {
        bumpInput();
        boolean r = nativeEngine.revert();
        if (r) actFast();
        return r;
    }

    public boolean setLanguage(String code) {
        if (!ensureLanguageData(code, contextModelEnabled())) return false;
        bumpInput();
        boolean r = nativeEngine.setLanguage(code);
        if (r) {
            warmupGen.incrementAndGet();
            act();
        }
        return r;
    }

    public boolean toggleLanguage() {
        String current = state.lang == null || state.lang.isEmpty() ? "ru" : state.lang;
        String target = "en".equalsIgnoreCase(current) ? "ru" : "en";
        if (!ensureLanguageData(target, contextModelEnabled())) return false;
        bumpInput();
        boolean r = nativeEngine.toggleLanguage();
        if (r) {
            warmupGen.incrementAndGet();
            act();
        }
        return r;
    }

    public boolean setText(String value) {
        bumpInput();
        boolean r = nativeEngine.setTextDeferred(value == null ? "" : value);
        if (r) {
            actFastNoSave();
            scheduleCandidateRefresh(false);
        }
        return r;
    }

    public boolean setTheme(String name) {
        boolean r = nativeEngine.setTheme(name);
        if (r) act();
        return r;
    }

    public boolean undo() {
        bumpInput();
        boolean r = nativeEngine.undo();
        if (r) actFast();
        return r;
    }

    public boolean redo() {
        bumpInput();
        boolean r = nativeEngine.redo();
        if (r) actFast();
        return r;
    }

    public boolean copy() {
        bumpInput();
        boolean r = nativeEngine.copy();
        if (r) {
            refresh();
            nativeEngine.setClipboardText(state.systemClipboard);
        }
        return r;
    }

    public boolean cut() {
        bumpInput();
        boolean r = nativeEngine.cut();
        if (r) {
            refresh();
            nativeEngine.setClipboardText(state.systemClipboard);
            act();
        }
        return r;
    }

    public boolean paste() {
        bumpInput();
        boolean r = nativeEngine.paste();
        if (r) act();
        return r;
    }

    public boolean insertText(String value) {
        bumpInput();
        boolean r = nativeEngine.insertText(value == null ? "" : value);
        if (r) actFast();
        return r;
    }

    public boolean insertAccent(String value) {
        bumpInput();
        boolean r = nativeEngine.insertAccent(value == null ? "" : value);
        if (r) actFast();
        return r;
    }

    public boolean selectAll() {
        boolean r = nativeEngine.selectAll();
        if (r) actFastNoSave();
        return r;
    }

    public boolean trackpadToggle() {
        boolean r = nativeEngine.trackpadToggle();
        if (r) actFastNoSave();
        return r;
    }

    public boolean trackpadMove(int delta) {
        boolean r = nativeEngine.trackpadMove(delta);
        if (r) actFastNoSave();
        return r;
    }

    public boolean cursor(String action) {
        boolean r = nativeEngine.cursor(action);
        if (r) actFastNoSave();
        return r;
    }

    public boolean setMode(String value) {
        bumpInput();
        boolean r = nativeEngine.setMode(value);
        if (r) actNoSave();
        return r;
    }

    public boolean setShift(String value) {
        bumpInput();
        boolean r = nativeEngine.setShift(value);
        if (r) actNoSave();
        return r;
    }

    public boolean setVariant(String value) {
        bumpInput();
        boolean r = nativeEngine.setVariant(value == null ? "" : value);
        if (r) actNoSave();
        return r;
    }

    public boolean setInput(int inputType, int capsMode, int imeOptions) {
        return setInput(inputType, capsMode, imeOptions, false);
    }

    public boolean setInput(int inputType, int capsMode, int imeOptions, boolean newField) {
        bumpInput();
        boolean r = nativeEngine.setInputForField(inputType, capsMode, imeOptions,
                newField ? 1 : 0);
        if (r) actNoSave();
        return r;
    }

    public boolean setSetting(String key, boolean on) {
        boolean contextToggle = "context_model".equals(key) || "contextModel".equals(key);
        if (contextToggle && on) {
            boolean wasOn = contextModelEnabled();
            if (!wasOn) {
                String active = state.lang == null || state.lang.isEmpty() ? "ru" : state.lang;
                if (!ensureContextModelData(active)) return false;
                if (!reopenNative(active, "context_model", true)) return false;
                act();
                return true;
            }
        }
        boolean r = nativeEngine.setSetting(key, on);
        if (r) act();
        return r;
    }

    private boolean contextModelEnabled() {
        Boolean value = state.settings.get("context_model");
        return value == null || value;
    }

    private boolean ensureLanguageData(String language, boolean contextModel) {
        if (appContext == null) return true;
        try {
            EngineData.ensureForLanguage(appContext, EngineData.runtimeLanguage(language),
                    contextModel);
            return true;
        } catch (RuntimeException ex) {
            logDataBlocked("language");
            return false;
        }
    }

    private boolean ensureContextModelData(String language) {
        if (appContext == null) return true;
        try {
            EngineData.ensureForContextModel(appContext, EngineData.runtimeLanguage(language));
            return true;
        } catch (RuntimeException ex) {
            logDataBlocked("context_model");
            return false;
        }
    }

    private boolean ensureEmojiData() {
        if (appContext == null) return true;
        try {
            EngineData.ensureForEmoji(appContext);
            return true;
        } catch (RuntimeException ex) {
            logDataBlocked("emoji");
            return false;
        }
    }

    private static void logDataBlocked(String trigger) {
        if (!DebugLog.isEnabled()) return;
        DebugMetrics.increment("data.stage.blocked");
        DebugLog.w("betterkb.engine", "ev=engine.data_ensure_failed trigger=" + trigger);
    }

    /**
     * Reopens the native engine against the same data directory so a changed
     * on-disk frequency dictionary (for example a user-provided local override)
     * is loaded. State, user words and learned words are exported from the old
     * engine and imported into the fresh one. If the fresh engine cannot open or
     * restore state, the old engine stays active and this returns false.
     */
    public boolean reloadData() {
        if (!nativeEngine.isOpen()) return false;
        String active = state.lang == null || state.lang.isEmpty() ? "ru" : state.lang;
        if (!reopenNative(active, "data_reload", false)) return false;
        act();
        return true;
    }

    private boolean reopenNative(String activeLanguage, String reason, boolean forceContextModel) {
        long started = System.nanoTime();
        String saved = nativeEngine.isOpen() ? nativeEngine.exportState() : null;
        NativeEngine fresh = null;
        try {
            fresh = new NativeEngine(dataDir, activeLanguage);
            if (!fresh.isOpen()) {
                fresh.close();
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("engine.reopen.failed");
                    DebugLog.w("betterkb.engine", "ev=engine.reopen_failed reason=open_failed"
                            + " trigger=" + reason);
                }
                return false;
            }
            if (DebugLog.isEnabled()) fresh.setLog("debug", 1024);
            if (!FeaturePolicy.allowAutocorrectExperiments(BuildConfig.DEBUG)) {
                fresh.applyAutocorrectProfile(AutocorrectFeatureSettings.PROFILE_BALANCED);
            }
            boolean imported = saved == null || saved.isEmpty() || fresh.importState(saved);
            boolean contextOk = !forceContextModel || fresh.setSetting("context_model", true);
            if (!imported || !contextOk) {
                fresh.close();
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("engine.reopen.failed");
                    DebugLog.w("betterkb.engine", "ev=engine.reopen_failed reason=restore_failed"
                            + " trigger=" + reason);
                }
                return false;
            }
            if (!FeaturePolicy.allowAutocorrectExperiments(BuildConfig.DEBUG)) {
                fresh.resetAutocorrectRuntime();
            }
            if (forceContextModel || contextModelEnabled()) fresh.ensureQ6();
            refreshGate.advance();
            NativeEngine old = nativeEngine;
            nativeEngine = fresh;
            fresh = null;
            if (old != null) {
                try {
                    old.close();
                } catch (RuntimeException ignored) {
                }
            }
            if (DebugLog.isEnabled()) {
                long ms = Math.max(0L, (System.nanoTime() - started) / 1_000_000L);
                DebugMetrics.increment("engine.reopen." + reason);
                DebugMetrics.observe("engine.reopen_ms", ms);
                DebugLog.d(DebugLog.PERF_TAG, "engine.reopen reason=" + reason
                        + " active=" + activeLanguage + " ms=" + ms);
            }
            return true;
        } catch (Throwable ex) {
            if (fresh != null) {
                try {
                    fresh.close();
                } catch (RuntimeException ignored) {
                }
            }
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("engine.reopen.failed");
                DebugLog.w("betterkb.engine", "ev=engine.reopen_failed reason="
                        + ex.getClass().getSimpleName() + " trigger=" + reason);
            }
            return false;
        }
    }

    /** Apply one typed numeric tuning parameter; native side clamps and sanitizes. */
    public boolean setTuningValue(String key, double value) {
        boolean r = nativeEngine.setTuningValue(key, value);
        if (r) act();
        return r;
    }

    /** Switch one engine-level experimental autocorrect feature. */
    public boolean setAutocorrectFeature(String key, boolean on) {
        boolean r = nativeEngine.setAutocorrectFeature(key, on);
        if (r) act();
        return r;
    }

    /** Apply one engine-level autocorrect feature profile. */
    public boolean applyAutocorrectProfile(String id) {
        boolean r = nativeEngine.applyAutocorrectProfile(id);
        if (r) act();
        return r;
    }

    /** Switch the opt-in runtime scoring path between Legacy and Unified. */
    public boolean setAutocorrectScoringMode(String mode) {
        boolean r = nativeEngine.setAutocorrectScoringMode(mode);
        if (r) act();
        return r;
    }

    /** Select the unified scoring variant; unknown values are rejected. */
    public boolean setAutocorrectScoringVariant(String variant) {
        boolean r = nativeEngine.setAutocorrectScoringVariant(variant);
        if (r) act();
        return r;
    }

    /** Select the opt-in safety guard preset; unknown values are rejected. */
    public boolean setAutocorrectGuard(String guard) {
        boolean r = nativeEngine.setAutocorrectGuard(guard);
        if (r) act();
        return r;
    }

    /** Apply only the numeric calibration part of a preset id. */
    public boolean applyCalibrationPreset(String id) {
        boolean r = nativeEngine.applyTuningPreset(id);
        if (r) refresh();
        return r;
    }

    /** Apply boolean and numeric parts of a tuning preset. */
    public TuningSettings.ApplyResult applyTuningPreset(String id) {
        TuningSettings.ApplyResult result = TuningSettings.applyPreset(id, this::setSetting);
        if (result.unknown) return result;
        if (nativeEngine.applyTuningPreset(id)) {
            refresh();
            return result;
        }
        return result.withFailed("calibration");
    }

    /** Reset boolean settings, numeric calibration and tuner to defaults. */
    public TuningSettings.ApplyResult resetTuning() {
        TuningSettings.ApplyResult result = TuningSettings.reset(this::setSetting);
        if (nativeEngine.resetTuning()) {
            refresh();
            return result;
        }
        return result.withFailed("tuning");
    }

    /** Reset numeric calibration and tuner defaults without touching booleans. */
    public boolean resetCalibrationTuning() {
        boolean r = nativeEngine.resetTuning();
        if (r) refresh();
        return r;
    }

    public boolean setTunerEnabled(boolean on) {
        boolean r = nativeEngine.setTunerEnabled(on);
        if (r) act();
        return r;
    }

    public boolean applyTuner() {
        boolean r = nativeEngine.tunerApply();
        if (r) act();
        return r;
    }

    public boolean resetTuner() {
        boolean r = nativeEngine.resetTuner();
        if (r) act();
        return r;
    }

    public boolean setPhonetic(boolean on) {
        boolean r = nativeEngine.setPhonetic(on);
        if (r) act();
        return r;
    }

    public boolean setIncognito(boolean on) {
        boolean r = nativeEngine.setIncognito(on);
        if (r) refresh();
        return r;
    }

    public boolean addWord(String word) {
        boolean r = nativeEngine.addWord(word);
        if (r) act();
        return r;
    }

    public boolean removeWord(String word) {
        boolean r = nativeEngine.removeWord(word);
        if (r) act();
        return r;
    }

    public boolean removeLearnedWord(String word) {
        boolean r = nativeEngine.removeLearnedWord(word);
        if (r) act();
        return r;
    }

    public boolean clearLearnedWords() {
        boolean r = nativeEngine.clearLearnedWords();
        if (r) act();
        return r;
    }

    public boolean blockWord(String word) {
        boolean r = nativeEngine.blockWord(word);
        if (r) {
            invalidateSuggestionWork();
            act();
            notifyCandidatesRefreshed();
        }
        return r;
    }

    public boolean unblockWord(String word) {
        boolean r = nativeEngine.unblockWord(word);
        if (r) {
            invalidateSuggestionWork();
            act();
            notifyCandidatesRefreshed();
        }
        return r;
    }

    public boolean rememberClip(String value) {
        if (value == null || value.trim().isEmpty()) return false;
        boolean r = nativeEngine.rememberClip(value, System.currentTimeMillis());
        if (r) act();
        return r;
    }

    public void clipboardDelete(String value) {
        if (nativeEngine.clipboardDelete(value)) act();
    }

    public void clipboardClear() {
        if (nativeEngine.clipboardClear()) act();
    }

    public void clipboardClearUnpinned() {
        if (nativeEngine.clipboardClearUnpinned()) act();
    }

    public boolean setClipboardPinned(String value, boolean pinned) {
        if (value == null) return false;
        boolean r = nativeEngine.clipboardSetPinned(value, pinned);
        if (r) act();
        return r;
    }

    public void setClipboardText(String value) {
        state.systemClipboard = value == null ? "" : value;
        nativeEngine.setClipboardText(state.systemClipboard);
    }

    public List<String> emojiSearch(String query, int limit) {
        List<String> out = new ArrayList<>();
        if (!ensureEmojiData()) return out;
        try {
            JSONArray arr = new JSONArray(nativeEngine.emojiSearch(query, limit));
            for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
        } catch (JSONException ignored) {
        }
        return out;
    }

    public boolean launcherAdd(String component, String label, boolean floating) {
        boolean r = nativeEngine.launcherAdd(component, label, floating);
        if (r) act();
        return r;
    }

    public boolean launcherRemove(String component) {
        boolean r = nativeEngine.launcherRemove(component);
        if (r) act();
        return r;
    }

    public boolean toggleExtension(String key, boolean on) {
        boolean r = nativeEngine.toggleExtension(key, on);
        if (r) act();
        return r;
    }

    public String transferExport(boolean asJson) {
        return nativeEngine.transferExport(asJson);
    }

    public int transferImport(String text) {
        int n = nativeEngine.transferImportCount(text);
        if (n > 0) act();
        return n;
    }
}
