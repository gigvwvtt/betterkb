package ru.betterkb.mobile.engine;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.betterkb.mobile.settings.TunerStatus;

/**
 * Mutable snapshot parsed from the Blood engine JSON. Owns state decoding and
 * layout parsing; {@link Engine} exposes commands and thread coordination.
 */
final class EngineState {
    String text = "";
    String lang = "ru";
    String mode = "letters";
    String shift = "off";
    int selStart = 0;
    int selEnd = 0;
    boolean allowSwipe = true;
    boolean phonetic = false;
    volatile boolean incognito = false;
    String perf = "";
    final List<String> candidates = new ArrayList<>();
    boolean candidatesExpanded = false;
    final List<String> clipboard = new ArrayList<>();
    final List<Engine.ClipboardEntry> clipboardEntries = new ArrayList<>();
    final List<String> userWords = new ArrayList<>();
    final List<String> learnedWords = new ArrayList<>();
    final List<String> blockedWords = new ArrayList<>();
    final List<String> extensions = new ArrayList<>();
    final List<Engine.LauncherApp> launcher = new ArrayList<>();
    final Map<String, Boolean> settings = new LinkedHashMap<>();
    final Map<String, Double> tuningValues = new LinkedHashMap<>();
    final Map<String, Boolean> tuningFeatures = new LinkedHashMap<>();
    String tuningPreset = "";
    String autocorrectFeatureProfile = "";
    String autocorrectScoringMode = "";
    String autocorrectScoringVariant = "";
    String autocorrectGuard = "";
    TunerStatus tuner = TunerStatus.defaults();
    final List<Engine.Theme> themes = new ArrayList<>();
    Engine.Theme theme = new Engine.Theme();
    boolean themeParsed = false;
    Engine.Layout layout = new Engine.Layout();
    String layoutKey = "";
    private String layoutLang;
    private String layoutMode;
    private boolean layoutPhonetic;
    boolean themesLoaded = false;
    private final FastStateDeltaParser fastParser = new FastStateDeltaParser();
    String systemClipboard = "";
    String contextFixOld = "";
    String contextFixNew = "";
    int contextFixStart = 0;
    int contextFixEnd = 0;

    void applyFull(String json, NativeEngine nativeEngine) {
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
            readCandidates(o);
            candidatesExpanded = o.optBoolean("candidates_expanded", false);
            readClipboard(o);
            readStringList(o, "user_words", userWords);
            readStringList(o, "learned_words", learnedWords);
            readStringList(o, "blocked", blockedWords);
            readStringList(o, "extensions", extensions);
            readLauncher(o);
            readSettings(o);
            readTuning(o);
            JSONObject t = o.optJSONObject("theme");
            if (t != null) {
                String themeKey = t.optString("key", "");
                if (!themeParsed || themeKey.isEmpty() || theme == null
                        || !themeKey.equals(theme.key)) {
                    theme = Engine.Theme.fromJson(t);
                    themeParsed = true;
                }
            }
            parseContextFix(o);
            if (layoutFieldsChanged()) {
                reloadLayout(nativeEngine);
            }
        } catch (JSONException ignored) {
        }
    }

    /**
     * Applies a fast delta. Returns false when the delta base does not match
     * the current text so the caller can fall back to a full refresh.
     */
    boolean applyFast(String json, NativeEngine nativeEngine) {
        FastStateDeltaParser p = fastParser;
        if (!p.parse(json)) {
            return applyFastJson(json, nativeEngine);
        }
        String nextText;
        if (p.hasText) {
            nextText = p.text;
        } else {
            String next = EngineDelta.applyTextDelta(text, p.prefix, p.oldLen, p.suffix);
            if (next == null) return false;
            nextText = next;
        }
        text = nextText;
        if (p.hasLang) lang = p.lang;
        if (p.hasMode) mode = p.mode;
        if (p.hasShift) shift = p.shift;
        if (p.hasSelStart) selStart = p.selStart;
        if (p.hasSelEnd) selEnd = p.selEnd;
        if (p.hasAllowSwipe) allowSwipe = p.allowSwipe;
        if (p.hasPhonetic) phonetic = p.phonetic;
        if (p.hasPerf) perf = p.perf;
        candidates.clear();
        candidates.addAll(p.candidates);
        if (p.hasCandidatesExpanded) candidatesExpanded = p.candidatesExpanded;
        if (p.hasContextFix) {
            contextFixOld = p.contextFixOld;
            contextFixNew = p.contextFixNew;
            contextFixStart = p.contextFixStart;
            contextFixEnd = p.contextFixEnd;
        } else {
            contextFixOld = "";
            contextFixNew = "";
            contextFixStart = 0;
            contextFixEnd = 0;
        }
        if (layoutFieldsChanged()) {
            reloadLayout(nativeEngine);
        }
        return true;
    }

    private boolean applyFastJson(String json, NativeEngine nativeEngine) {
        try {
            JSONObject o = new JSONObject(json);
            if (o.has("text")) {
                text = o.optString("text", text);
            } else {
                String next = EngineDelta.applyTextDelta(text, o.optInt("p", -1),
                        o.optInt("old_len", -1), o.optString("s", null));
                if (next == null) return false;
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
            readCandidates(o);
            if (o.has("candidates_expanded")) {
                candidatesExpanded = o.optBoolean("candidates_expanded", false);
            }
            parseContextFix(o);
            if (layoutFieldsChanged()) {
                reloadLayout(nativeEngine);
            }
            return true;
        } catch (JSONException ignored) {
            return true;
        }
    }

    private void readCandidates(JSONObject o) {
        candidates.clear();
        JSONArray arr = o.optJSONArray("candidates");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) candidates.add(arr.optString(i));
        }
    }

    private void readClipboard(JSONObject o) {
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
                clipboardEntries.add(new Engine.ClipboardEntry(
                        eo.optString("text", ""),
                        eo.optLong("time", 0L),
                        eo.optBoolean("pinned", false)));
            }
        } else {
            for (String value : clipboard) {
                clipboardEntries.add(new Engine.ClipboardEntry(value, 0L, false));
            }
        }
        if (cl == null && cle != null) {
            for (Engine.ClipboardEntry value : clipboardEntries) clipboard.add(value.text);
        }
    }

    private static void readStringList(JSONObject o, String name, List<String> target) {
        target.clear();
        JSONArray arr = o.optJSONArray(name);
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) target.add(arr.optString(i));
        }
    }

    private void readLauncher(JSONObject o) {
        launcher.clear();
        JSONArray la = o.optJSONArray("launcher");
        if (la != null) {
            for (int i = 0; i < la.length(); i++) {
                JSONObject a = la.optJSONObject(i);
                if (a == null) continue;
                Engine.LauncherApp app = new Engine.LauncherApp();
                app.component = a.optString("component", "");
                app.label = a.optString("label", "");
                app.floating = a.optBoolean("floating", false);
                launcher.add(app);
            }
        }
    }

    private void readSettings(JSONObject o) {
        settings.clear();
        JSONObject st = o.optJSONObject("settings");
        if (st != null) {
            Iterator<String> keys = st.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                settings.put(k, st.optBoolean(k, false));
            }
        }
    }

    private void readTuning(JSONObject o) {
        tuningValues.clear();
        tuningFeatures.clear();
        tuningPreset = "";
        autocorrectFeatureProfile = "";
        autocorrectScoringMode = "";
        autocorrectScoringVariant = "";
        autocorrectGuard = "";
        tuner = TunerStatus.defaults();
        JSONObject tuning = o.optJSONObject("tuning");
        if (tuning == null) return;
        tuningPreset = tuning.optString("preset", "");
        autocorrectFeatureProfile = tuning.optString("feature_profile", "");
        autocorrectScoringMode = tuning.optString("scoring_mode", "");
        autocorrectScoringVariant = tuning.optString("scoring_variant", "");
        autocorrectGuard = tuning.optString("guard", "");
        JSONObject features = tuning.optJSONObject("features");
        if (features != null) {
            Iterator<String> keys = features.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (key == null || key.isEmpty()) continue;
                tuningFeatures.put(key, features.optBoolean(key, false));
            }
        }
        JSONObject values = tuning.optJSONObject("values");
        if (values != null) {
            Iterator<String> keys = values.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (key == null || key.isEmpty() || values.isNull(key)) continue;
                Object raw = values.opt(key);
                if (raw instanceof Number) {
                    tuningValues.put(key, ((Number) raw).doubleValue());
                }
            }
        }
        JSONObject tunerObj = tuning.optJSONObject("tuner");
        if (tunerObj != null) tuner = TunerStatus.fromJson(tunerObj);
    }

    private void readLayout(NativeEngine nativeEngine) {
        String json = nativeEngine.layoutJson();
        if (json == null || json.isEmpty()) return;
        try {
            JSONObject o = new JSONObject(json);
            Engine.Layout l = new Engine.Layout();
            l.id = o.optString("id", "en");
            l.width = (float) o.optDouble("width", 1000.0);
            l.height = (float) o.optDouble("height", 480.0);
            JSONArray arr = o.optJSONArray("keys");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject k = arr.optJSONObject(i);
                    if (k == null) continue;
                    Engine.Key key = new Engine.Key();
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

    private void reloadLayout(NativeEngine nativeEngine) {
        readLayout(nativeEngine);
    }

    private boolean layoutFieldsChanged() {
        return layoutLang == null || !layoutLang.equals(lang)
                || !layoutMode.equals(mode) || layoutPhonetic != phonetic;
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

    void clearThemes() {
        themes.clear();
        themesLoaded = false;
    }
}
