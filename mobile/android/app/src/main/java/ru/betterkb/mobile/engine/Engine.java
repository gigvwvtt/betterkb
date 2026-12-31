package ru.betterkb.mobile.engine;

import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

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
        public String key = "fresh";
        public String name = "Fresh";
        public boolean dark = true;
        public int bg1 = 0xFF141E30, bg2 = 0xFF243B55, bg3 = 0xFF243B55;
        public int keyBg = 0x26FFFFFF, keyFg = 0xFFE6EDF7;
        public int buttonBg = 0x14FFFFFF, buttonFg = 0xFFE6EDF7;
        public int actionBg = 0xFF60A5FA, actionFg = 0xFF60A5FA;
        public int spaceBg = 0x26FFFFFF, spaceFg = 0xFFE6EDF7;
        public int suggestionFg = 0xB3E6EDF7, selectedFg = 0xFF60A5FA;
        public int swipe = 0xFFE6EDF7;
        public int hoverBg = 0x73F8F8F8, hoverFg = 0xFF322659;
        public String style = "";
        public String extra = "";
        public String color = "";
        public String backgroundImage = "";
        public String preview = "";
        public boolean prefersNoSpaceShape = false;
        public String companion = "";
        public boolean companionIsDark = false;

        public static Theme fromJson(JSONObject t) {
            Theme nt = new Theme();
            nt.key = t.optString("key", "fresh");
            nt.name = t.optString("name", nt.key);
            nt.dark = t.optBoolean("dark", true);
            nt.bg1 = color(t.optString("bg1"), 0xFF141E30);
            nt.bg2 = color(t.optString("bg2"), nt.bg1);
            nt.bg3 = color(t.optString("bg3"), nt.bg2);
            nt.keyBg = color(t.optString("key_bg"), 0x26FFFFFF);
            nt.keyFg = color(t.optString("key_fg"), 0xFFE6EDF7);
            nt.buttonBg = color(t.optString("button_bg"), 0x14FFFFFF);
            nt.buttonFg = color(t.optString("button_fg"), 0xFFE6EDF7);
            nt.actionBg = color(t.optString("action_bg"), 0xFF60A5FA);
            nt.actionFg = color(t.optString("action_fg"), 0xFFE6EDF7);
            nt.spaceBg = color(t.optString("space_bg"), 0x26FFFFFF);
            nt.spaceFg = color(t.optString("space_fg"), 0xFFE6EDF7);
            nt.suggestionFg = color(t.optString("suggestion_fg"), 0xB3E6EDF7);
            nt.selectedFg = color(t.optString("selected_fg"), 0xFF60A5FA);
            nt.swipe = color(t.optString("swipe"), 0xFFE6EDF7);
            nt.hoverBg = color(t.optString("hover_bg"), 0x73F8F8F8);
            nt.hoverFg = color(t.optString("hover_fg"), 0xFF322659);
            nt.style = t.optString("style", "");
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

    private final NativeEngine nativeEngine;
    private final File stateFile;
    private final Object saveLock = new Object();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean dirty = false;
    private volatile boolean candidateDirty = false;
    private final List<Runnable> onCandidatesRefreshed = new ArrayList<>();
    private Runnable pendingCandidates;
    private final AtomicInteger refreshSeq = new AtomicInteger();
    private final AtomicInteger inputGen = new AtomicInteger();
    public interface SwipeCallback {
        void onSwipeResult(boolean handled);
    }

    private static final long CANDIDATE_DELAY_MS = 80L;
    private static final long CANDIDATE_DELAY_FAST_MS = 160L;
    private static final long FAST_TYPING_GAP_NS = 250_000_000L;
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

    private String text = "";
    private String lang = "ru";
    private String mode = "letters";
    private String shift = "off";
    private int selStart = 0, selEnd = 0;
    private boolean allowSwipe = true;
    private boolean phonetic = false;
    private volatile boolean incognito = false;
    private String perf = "";
    private final List<String> candidates = new ArrayList<>();
    private final List<String> clipboard = new ArrayList<>();
    private final List<ClipboardEntry> clipboardEntries = new ArrayList<>();
    private final List<String> userWords = new ArrayList<>();
    private final List<String> learnedWords = new ArrayList<>();
    private final List<String> blockedWords = new ArrayList<>();
    private final List<String> extensions = new ArrayList<>();
    private final List<LauncherApp> launcher = new ArrayList<>();
    private final Map<String, Boolean> settings = new LinkedHashMap<>();
    private final List<Theme> themes = new ArrayList<>();
    private Theme theme = new Theme();
    private Layout layout = new Layout();
    private String layoutKey = "";
    private String layoutLang;
    private String layoutMode;
    private boolean layoutPhonetic;
    private boolean themesLoaded = false;
    private String systemClipboard = "";
    private String contextFixOld = "";
    private String contextFixNew = "";
    private int contextFixStart = 0;
    private int contextFixEnd = 0;

    public Engine(String dataDir, String language) {
        stateFile = new File(dataDir, "state.txt");
        long t0 = System.nanoTime();
        nativeEngine = new NativeEngine(dataDir, language);
        long t1 = System.nanoTime();
        if (nativeEngine.isOpen()) {
            loadStateFile();
            long t2 = System.nanoTime();
            refresh();
            long t3 = System.nanoTime();
            Log.d("betterkb.perf", "engine init native=" + ((t1 - t0) / 1_000_000L)
                    + "ms state=" + ((t2 - t1) / 1_000_000L)
                    + "ms refresh=" + ((t3 - t2) / 1_000_000L) + "ms");
            candidateExecutor.execute(() -> {
                if (nativeEngine.isOpen()) nativeEngine.fastStateJson();
            });
            swipeExecutor.execute(() -> {
                if (nativeEngine.isOpen()) nativeEngine.fastStateJson();
            });
        }
    }

    private void loadStateFile() {
        if (!stateFile.isFile()) return;
        try (FileInputStream in = new FileInputStream(stateFile)) {
            byte[] buf = new byte[(int) Math.min(stateFile.length(), 4 * 1024 * 1024)];
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) break;
                off += n;
            }
            String state = new String(buf, 0, off, StandardCharsets.UTF_8);
            if (nativeEngine.importState(state)) {
                refresh();
            }
        } catch (IOException ignored) {
        }
    }

    private void scheduleSave() {
        dirty = true;
        mainHandler.removeCallbacks(saveTask);
        mainHandler.postDelayed(saveTask, 700);
    }

    public void flushState() {
        mainHandler.removeCallbacks(saveTask);
        boolean need = dirty || !stateFile.isFile();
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

    private void saveStateNow() {
        synchronized (saveLock) {
            if (!nativeEngine.isOpen()) return;
            long t0 = System.nanoTime();
            String state = nativeEngine.exportState();
            if (state == null || state.isEmpty()) return;
            try {
                File parent = stateFile.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                File tmp = new File(parent, stateFile.getName() + ".tmp");
                try (FileOutputStream out = new FileOutputStream(tmp)) {
                    out.write(state.getBytes(StandardCharsets.UTF_8));
                    out.getFD().sync();
                }
                if (!tmp.renameTo(stateFile)) {
                    try (FileOutputStream out = new FileOutputStream(stateFile)) {
                        out.write(state.getBytes(StandardCharsets.UTF_8));
                    }
                    if (!tmp.delete()) tmp.deleteOnExit();
                }
            } catch (IOException ignored) {
            }
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            if (ms >= 4) Log.d("betterkb.perf", "saveState " + state.length() + " chars " + ms + "ms");
        }
    }

    public boolean isOpen() {
        return nativeEngine.isOpen();
    }

    /** Releases transient native undo/gesture history on memory pressure. */
    public synchronized void trimMemory() {
        if (!nativeEngine.isOpen()) return;
        nativeEngine.trimMemory();
        themes.clear();
        themesLoaded = false;
    }

    public void reloadState() {
        if (!nativeEngine.isOpen()) return;
        loadStateFile();
        refresh();
    }

    public void close() {
        refreshSeq.incrementAndGet();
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
        try {
            JSONObject o = new JSONObject(json);
            text = o.optString("text", text);
            lang = o.optString("lang", lang);
            mode = o.optString("mode", mode);
            shift = o.optString("shift", shift);
            selStart = o.optInt("sel_start", selStart);
            selEnd = o.optInt("sel_end", selEnd);
            allowSwipe = o.optBoolean("allow_swipe", true);
            phonetic = o.optBoolean("phonetic", false);
            incognito = o.optBoolean("incognito", false);
            perf = o.optString("perf", "");
            systemClipboard = o.optString("system_clipboard", "");
            candidates.clear();
            JSONArray arr = o.optJSONArray("candidates");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) candidates.add(arr.optString(i));
            }
            clipboard.clear();
            clipboardEntries.clear();
            JSONArray cl = o.optJSONArray("clipboard");
            if (cl != null) {
                for (int i = 0; i < cl.length(); i++) clipboard.add(cl.optString(i));
            }
            JSONArray cle = o.optJSONArray("clipboard_entries");
            if (cle != null) {
                for (int i = 0; i < cle.length(); i++) {
                    JSONObject eo = cle.optJSONObject(i);
                    if (eo == null) continue;
                    clipboardEntries.add(new ClipboardEntry(
                            eo.optString("text", ""),
                            eo.optLong("time", 0L),
                            eo.optBoolean("pinned", false)));
                }
            } else {
                for (String value : clipboard) {
                    clipboardEntries.add(new ClipboardEntry(value, 0L, false));
                }
            }
            if (cl == null && cle != null) {
                for (ClipboardEntry value : clipboardEntries) clipboard.add(value.text);
            }
            userWords.clear();
            JSONArray uw = o.optJSONArray("user_words");
            if (uw != null) {
                for (int i = 0; i < uw.length(); i++) userWords.add(uw.optString(i));
            }
            learnedWords.clear();
            JSONArray lw = o.optJSONArray("learned_words");
            if (lw != null) {
                for (int i = 0; i < lw.length(); i++) learnedWords.add(lw.optString(i));
            }
            blockedWords.clear();
            JSONArray bw = o.optJSONArray("blocked");
            if (bw != null) {
                for (int i = 0; i < bw.length(); i++) blockedWords.add(bw.optString(i));
            }
            extensions.clear();
            JSONArray ex = o.optJSONArray("extensions");
            if (ex != null) {
                for (int i = 0; i < ex.length(); i++) extensions.add(ex.optString(i));
            }
            launcher.clear();
            JSONArray la = o.optJSONArray("launcher");
            if (la != null) {
                for (int i = 0; i < la.length(); i++) {
                    JSONObject a = la.optJSONObject(i);
                    if (a == null) continue;
                    LauncherApp app = new LauncherApp();
                    app.component = a.optString("component", "");
                    app.label = a.optString("label", "");
                    app.floating = a.optBoolean("floating", false);
                    launcher.add(app);
                }
            }
            settings.clear();
            JSONObject st = o.optJSONObject("settings");
            if (st != null) {
                Iterator<String> keys = st.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    settings.put(k, st.optBoolean(k, false));
                }
            }
            JSONObject t = o.optJSONObject("theme");
            if (t != null) {
                theme = Theme.fromJson(t);
            }
            parseContextFix(o);
            if (layoutFieldsChanged()) {
                reloadLayout();
            }
        } catch (JSONException ignored) {
        }
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        if (ms >= 3) Log.d("betterkb.perf", "refresh " + jsonLen + " chars " + ms + "ms");
    }

    private void reloadLayout() {
        String json = nativeEngine.layoutJson();
        if (json == null || json.isEmpty()) return;
        try {
            JSONObject o = new JSONObject(json);
            Layout l = new Layout();
            l.id = o.optString("id", "en");
            l.width = (float) o.optDouble("width", 1000.0);
            l.height = (float) o.optDouble("height", 480.0);
            JSONArray arr = o.optJSONArray("keys");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject k = arr.optJSONObject(i);
                    if (k == null) continue;
                    Key key = new Key();
                    key.label = k.optString("label", "");
                    key.labelLower = key.label.toLowerCase(Locale.ROOT);
                    key.labelUpper = key.label.toUpperCase(Locale.ROOT);
                    key.hint = k.optString("hint", "");
                    key.x = (float) k.optDouble("x", 0.0);
                    key.y = (float) k.optDouble("y", 0.0);
                    key.w = (float) k.optDouble("w", 1.0);
                    key.h = (float) k.optDouble("h", 1.0);
                    key.kind = k.optInt("kind", 0);
                    l.keys.add(key);
                }
            }
            layout = l;
            layoutLang = lang;
            layoutMode = mode;
            layoutPhonetic = phonetic;
            layoutKey = lang + ":" + mode + ":" + phonetic;
        } catch (JSONException ignored) {
        }
    }

    private boolean layoutFieldsChanged() {
        return layoutLang == null || !layoutLang.equals(lang)
                || !layoutMode.equals(mode) || layoutPhonetic != phonetic;
    }

    private static int color(String s, int fallback) {
        if (s == null || s.isEmpty()) return fallback;
        String v = s.trim();
        try {
            if (v.startsWith("#")) {
                if (v.length() == 4 || v.length() == 5) {
                    StringBuilder b = new StringBuilder("#");
                    for (int i = 1; i < v.length(); i++) {
                        b.append(v.charAt(i)).append(v.charAt(i));
                    }
                    v = b.toString();
                }
                return Color.parseColor(v);
            }
        } catch (IllegalArgumentException ignored) {
        }
        return fallback;
    }

    public String text() { return text; }
    public String lang() { return lang; }
    public String mode() { return mode; }
    public String layoutKey() { return layoutKey; }
    public String shift() { return shift; }
    public boolean shiftActive() { return !"off".equals(shift); }
    public int selStart() { return selStart; }
    public int selEnd() { return selEnd; }
    public boolean allowSwipe() { return allowSwipe; }
    public boolean phonetic() { return phonetic; }
    public List<String> candidates() { return candidates; }
    public List<String> clipboard() { return clipboard; }
    public List<ClipboardEntry> clipboardEntries() { return clipboardEntries; }
    public List<String> userWords() { return userWords; }
    public List<String> learnedWords() { return learnedWords; }
    public List<String> blockedWords() { return blockedWords; }
    public List<String> extensions() { return extensions; }
    public List<LauncherApp> launcher() { return launcher; }
    public Map<String, Boolean> settings() { return settings; }
    public boolean flag(String key) { return Boolean.TRUE.equals(settings.get(key)); }
    public boolean incognito() { return incognito; }
    public String systemClipboard() { return systemClipboard; }
    public Theme theme() { return theme; }
    public Layout layout() { return layout; }

    public List<Theme> themes() {
        if (!themesLoaded && nativeEngine.isOpen()) {
            themes.clear();
            try {
                JSONArray arr = new JSONArray(nativeEngine.themesJson());
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) themes.add(Theme.fromJson(o));
                }
                themesLoaded = !themes.isEmpty();
            } catch (JSONException ignored) {
            }
        }
        return themes;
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
        if (oldText == null || suffix == null) return null;
        if (oldLen < 0 || oldText.length() != oldLen) return null;
        if (prefix < 0 || prefix > oldLen) return null;
        if (prefix == oldText.length()) {
            return suffix.isEmpty() ? oldText : oldText.concat(suffix);
        }
        String head = oldText.substring(0, prefix);
        return suffix.isEmpty() ? head : head.concat(suffix);
    }

    private void refreshFast() {
        if (!nativeEngine.isOpen()) return;
        long t0 = System.nanoTime();
        String json = nativeEngine.fastStateDeltaJson();
        if (json == null || json.isEmpty()) return;
        final int jsonLen = json.length();
        try {
            JSONObject o = new JSONObject(json);
            if (o.has("text")) {
                text = o.optString("text", text);
            } else {
                String next = applyTextDelta(text, o.optInt("p", -1),
                        o.optInt("old_len", -1), o.optString("s", null));
                if (next == null) {
                    refresh();
                    return;
                }
                text = next;
            }
            lang = o.optString("lang", lang);
            mode = o.optString("mode", mode);
            shift = o.optString("shift", shift);
            selStart = o.optInt("sel_start", selStart);
            selEnd = o.optInt("sel_end", selEnd);
            allowSwipe = o.optBoolean("allow_swipe", allowSwipe);
            phonetic = o.optBoolean("phonetic", phonetic);
            perf = o.optString("perf", perf);
            candidates.clear();
            JSONArray arr = o.optJSONArray("candidates");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) candidates.add(arr.optString(i));
            }
            parseContextFix(o);
            if (layoutFieldsChanged()) {
                reloadLayout();
            }
        } catch (JSONException ignored) {
        }
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        if (ms >= 3) Log.d("betterkb.perf", "refreshFast " + jsonLen + " chars " + ms + "ms");
    }

    private void parseContextFix(JSONObject o) {
        JSONObject cf = o.optJSONObject("context_fix");
        if (cf == null) {
            contextFixOld = "";
            contextFixNew = "";
            contextFixStart = 0;
            contextFixEnd = 0;
            return;
        }
        contextFixOld = cf.optString("old", "");
        contextFixNew = cf.optString("new", "");
        contextFixStart = cf.optInt("start", 0);
        contextFixEnd = cf.optInt("end", 0);
    }

    public boolean hasContextFix() {
        return !contextFixOld.isEmpty() && !contextFixNew.isEmpty();
    }

    public String contextFixOld() { return contextFixOld; }
    public String contextFixNew() { return contextFixNew; }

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
        for (Runnable listener : new ArrayList<>(onCandidatesRefreshed)) {
            listener.run();
        }
    }

    private void scheduleCandidateRefresh() {
        if (pendingCandidates != null) mainHandler.removeCallbacks(pendingCandidates);
        long now = System.nanoTime();
        long gap = lastInputNanos == 0L ? 0L : now - lastInputNanos;
        lastInputNanos = now;
        long delay = gap < FAST_TYPING_GAP_NS ? CANDIDATE_DELAY_FAST_MS : CANDIDATE_DELAY_MS;
        final int seq = refreshSeq.incrementAndGet();
        candidateDirty = true;
        pendingCandidates = () -> {
            pendingCandidates = null;
            if (!nativeEngine.isOpen()) return;
            candidateExecutor.execute(() -> {
                if (seq != refreshSeq.get()) return;
                long start = System.nanoTime();
                nativeEngine.refreshCandidates();
                long nativeMs = (System.nanoTime() - start) / 1_000_000L;
                if (seq != refreshSeq.get()) return;
                candidateDirty = false;
                mainHandler.post(() -> {
                    if (seq != refreshSeq.get()) return;
                    long r0 = System.nanoTime();
                    refreshFast();
                    long refreshMs = (System.nanoTime() - r0) / 1_000_000L;
                    Log.d("betterkb.perf", "candidates bg=" + nativeMs + "ms refresh=" + refreshMs + "ms "
                            + perf + " [" + String.join(",", candidates) + "]");
                    notifyCandidatesRefreshed();
                });
            });
        };
        mainHandler.postDelayed(pendingCandidates, delay);
    }

    private void flushCandidateRefresh() {
        if (pendingCandidates != null) {
            mainHandler.removeCallbacks(pendingCandidates);
            pendingCandidates = null;
        }
        refreshSeq.incrementAndGet();
        if (!candidateDirty || !nativeEngine.isOpen()) return;
        candidateDirty = false;
        nativeEngine.refreshCandidates();
        refreshFast();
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
        if (r) scheduleCandidateRefresh();
        long t2 = System.nanoTime();
        long nativeMs = (t1 - t0) / 1_000_000L;
        long actMs = (t2 - t1) / 1_000_000L;
        if (nativeMs + actMs >= 3) {
            Log.d("betterkb.perf", "engine.slideTap=" + label + " shift=" + fromShift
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
        if (r) scheduleCandidateRefresh();
        long t2 = System.nanoTime();
        long nativeMs = (t1 - t0) / 1_000_000L;
        long actMs = (t2 - t1) / 1_000_000L;
        if (nativeMs + actMs >= 3) {
            Log.d("betterkb.perf", "engine.tap=" + label + " native=" + nativeMs + "ms act=" + actMs + "ms");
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
                    Log.d("betterkb.perf", "swipe match stale " + ms + "ms");
                    return;
                }
                if (ok) {
                    refreshFast();
                    scheduleSave();
                }
                if (callback != null) callback.onSwipeResult(ok);
                Log.d("betterkb.perf", "swipe match ok=" + ok + " " + ms + "ms");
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

    public boolean cycle(int delta) {
        bumpInput();
        flushCandidateRefresh();
        boolean r = nativeEngine.cycle(delta);
        if (r) actFast();
        return r;
    }

    /** Fleksy swipe-up dictionary toggle for an explicit word. */
    public int toggleUserWord(String word) {
        bumpInput();
        flushCandidateRefresh();
        int r = nativeEngine.toggleWord(word);
        if (r != 0) act();
        return r;
    }

    /** Fleksy swipe-up dictionary toggle for the word before the cursor. */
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
        bumpInput();
        boolean r = nativeEngine.setLanguage(code);
        if (r) act();
        return r;
    }

    public boolean toggleLanguage() {
        bumpInput();
        boolean r = nativeEngine.toggleLanguage();
        if (r) act();
        return r;
    }

    public boolean setText(String value) {
        bumpInput();
        boolean r = nativeEngine.setTextDeferred(value == null ? "" : value);
        if (r) {
            actFastNoSave();
            scheduleCandidateRefresh();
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
            nativeEngine.setClipboardText(systemClipboard);
        }
        return r;
    }

    public boolean cut() {
        bumpInput();
        boolean r = nativeEngine.cut();
        if (r) {
            refresh();
            nativeEngine.setClipboardText(systemClipboard);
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
        bumpInput();
        boolean r = nativeEngine.setInput(inputType, capsMode, imeOptions);
        if (r) actNoSave();
        return r;
    }

    public boolean setSetting(String key, boolean on) {
        boolean r = nativeEngine.setSetting(key, on);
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
        if (r) act();
        return r;
    }

    public boolean unblockWord(String word) {
        boolean r = nativeEngine.unblockWord(word);
        if (r) act();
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

    public boolean setClipboardPinned(String value, boolean pinned) {
        if (value == null) return false;
        boolean r = nativeEngine.clipboardSetPinned(value, pinned);
        if (r) act();
        return r;
    }

    public void setClipboardText(String value) {
        systemClipboard = value == null ? "" : value;
        nativeEngine.setClipboardText(systemClipboard);
    }

    public List<String> emojiSearch(String query, int limit) {
        List<String> out = new ArrayList<>();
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
