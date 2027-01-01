package ru.betterkb.mobile.settings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure tuning catalog for Settings toggles, presets and reset.
 *
 * <p>Keys match the boolean settings persisted by Blood (settings.blood
 * BOOL_KEYS). Defaults match the Android product defaults: every value equals
 * kb.settings.defaults() except autoCapsBox, which EngineHolder turns off once
 * on first launch.
 *
 * <p>Presets cover only the autocorrect and suggestion subset. Gestures,
 * privacy, sound and debug flags stay under explicit user control.
 *
 * <p>{@code clipboard_suggestions} is intentionally absent from this catalog
 * and from presets: the owner deferred that feature, no Blood consumer reads
 * the setting, and the legacy Blood {@code BOOL_KEYS} entry is kept only for
 * state compatibility/hidden storage.
 */
public final class TuningSettings {
    public static final String PRESET_STRICT = "strict";
    public static final String PRESET_BALANCED = "balanced";
    public static final String PRESET_RELAXED = "relaxed";

    public static final String METRIC_PRESET = "state.tuning.preset";
    public static final String METRIC_PRESET_PREFIX = "state.tuning.preset.";
    public static final String METRIC_RESET = "state.tuning.reset";
    public static final String METRIC_FAILED = "state.tuning.failed";
    public static final String METRIC_CHANGE = "state.tuning.change";

    public interface Setter {
        boolean set(String key, boolean value);
    }

    public static final class ApplyResult {
        public final String id;
        public final boolean unknown;
        public final List<String> applied;
        public final List<String> failed;

        ApplyResult(String id, boolean unknown, List<String> applied, List<String> failed) {
            this.id = id;
            this.unknown = unknown;
            this.applied = Collections.unmodifiableList(new ArrayList<>(applied));
            this.failed = Collections.unmodifiableList(new ArrayList<>(failed));
        }

        public boolean ok() {
            return !unknown && failed.isEmpty();
        }

        public ApplyResult withFailed(String key) {
            List<String> next = new ArrayList<>(failed);
            if (key != null && !next.contains(key)) next.add(key);
            return new ApplyResult(id, unknown, new ArrayList<>(applied), next);
        }
    }

    private static final Map<String, Boolean> DEFAULTS = buildDefaults();
    public static final List<String> KEYS = Collections.unmodifiableList(
            new ArrayList<>(DEFAULTS.keySet()));

    public static final List<String> PRESET_KEYS = Collections.unmodifiableList(Arrays.asList(
            "auto_correct",
            "autocorrect_after_punctuation",
            "typo_guard",
            "backspace_undo_autocorrection",
            "smart_space",
            "doubleSpaceTapAddsPunctuation",
            "multipleSpaceTapAddsPunctuation",
            "auto_learn",
            "next_word_predictions",
            "context_model",
            "emoji_suggestions",
            "autoCapsBox"));

    private static final Map<String, Map<String, Boolean>> PRESETS = buildPresets();

    private TuningSettings() {
    }

    private static Map<String, Boolean> buildDefaults() {
        LinkedHashMap<String, Boolean> out = new LinkedHashMap<>();
        out.put("swipe_typing", true);
        out.put("swipeLeft", true);
        out.put("swipeRightToAddSpace", true);
        out.put("holdSwipeDelete", true);
        out.put("record_gestures", false);
        out.put("slide_modifiers", true);
        out.put("autoCapsBox", false);
        out.put("next_word_predictions", true);
        out.put("context_model", true);
        out.put("emoji_suggestions", true);
        out.put("auto_yo", true);
        out.put("typo_guard", true);
        out.put("auto_learn", true);
        out.put("auto_correct", true);
        out.put("autocorrect_after_punctuation", false);
        out.put("doubleSpaceTapAddsPunctuation", true);
        out.put("multipleSpaceTapAddsPunctuation", true);
        out.put("smart_space", true);
        out.put("backspace_undo_autocorrection", false);
        return Collections.unmodifiableMap(out);
    }

    private static Map<String, Map<String, Boolean>> buildPresets() {
        Map<String, Map<String, Boolean>> out = new LinkedHashMap<>();

        Map<String, Boolean> strict = new LinkedHashMap<>();
        strict.put("auto_correct", true);
        strict.put("autocorrect_after_punctuation", true);
        strict.put("typo_guard", true);
        strict.put("backspace_undo_autocorrection", true);
        strict.put("smart_space", true);
        strict.put("doubleSpaceTapAddsPunctuation", true);
        strict.put("multipleSpaceTapAddsPunctuation", true);
        strict.put("auto_learn", false);
        strict.put("next_word_predictions", true);
        strict.put("context_model", true);
        strict.put("emoji_suggestions", false);
        strict.put("autoCapsBox", true);

        Map<String, Boolean> balanced = new LinkedHashMap<>();
        for (String key : PRESET_KEYS) {
            balanced.put(key, DEFAULTS.get(key));
        }

        Map<String, Boolean> relaxed = new LinkedHashMap<>();
        relaxed.put("auto_correct", true);
        relaxed.put("autocorrect_after_punctuation", false);
        relaxed.put("typo_guard", true);
        relaxed.put("backspace_undo_autocorrection", true);
        relaxed.put("smart_space", false);
        relaxed.put("doubleSpaceTapAddsPunctuation", false);
        relaxed.put("multipleSpaceTapAddsPunctuation", false);
        relaxed.put("auto_learn", true);
        relaxed.put("next_word_predictions", true);
        relaxed.put("context_model", true);
        relaxed.put("emoji_suggestions", true);
        relaxed.put("autoCapsBox", false);

        out.put(PRESET_STRICT, Collections.unmodifiableMap(strict));
        out.put(PRESET_BALANCED, Collections.unmodifiableMap(balanced));
        out.put(PRESET_RELAXED, Collections.unmodifiableMap(relaxed));
        return Collections.unmodifiableMap(out);
    }

    public static boolean isTuningKey(String key) {
        return key != null && DEFAULTS.containsKey(key);
    }

    public static Boolean defaultValue(String key) {
        return key == null ? null : DEFAULTS.get(key);
    }

    public static Map<String, Boolean> defaults() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(DEFAULTS));
    }

    public static List<String> presetIds() {
        return Collections.unmodifiableList(new ArrayList<>(PRESETS.keySet()));
    }

    public static Map<String, Boolean> presetValues(String id) {
        Map<String, Boolean> values = id == null ? null : PRESETS.get(id);
        if (values == null) return null;
        return Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static String detectPreset(Map<String, Boolean> current) {
        for (Map.Entry<String, Map<String, Boolean>> preset : PRESETS.entrySet()) {
            boolean matches = true;
            for (Map.Entry<String, Boolean> expected : preset.getValue().entrySet()) {
                boolean actual;
                if (current != null && current.containsKey(expected.getKey())) {
                    actual = Boolean.TRUE.equals(current.get(expected.getKey()));
                } else {
                    actual = Boolean.TRUE.equals(DEFAULTS.get(expected.getKey()));
                }
                if (actual != expected.getValue()) {
                    matches = false;
                    break;
                }
            }
            if (matches) return preset.getKey();
        }
        return null;
    }

    public static ApplyResult applyPreset(String id, Setter setter) {
        Map<String, Boolean> values = id == null ? null : PRESETS.get(id);
        if (values == null) {
            return new ApplyResult(id, true, Collections.emptyList(), Collections.emptyList());
        }
        return apply(id, values, setter);
    }

    public static ApplyResult reset(Setter setter) {
        return apply("reset", DEFAULTS, setter);
    }

    private static ApplyResult apply(String id, Map<String, Boolean> values, Setter setter) {
        List<String> applied = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        if (setter == null) {
            failed.addAll(values.keySet());
            return new ApplyResult(id, false, applied, failed);
        }
        for (Map.Entry<String, Boolean> entry : values.entrySet()) {
            boolean ok;
            try {
                ok = setter.set(entry.getKey(), entry.getValue());
            } catch (RuntimeException ex) {
                ok = false;
            }
            if (ok) applied.add(entry.getKey());
            else failed.add(entry.getKey());
        }
        return new ApplyResult(id, false, applied, failed);
    }

    public static String presetEventLine(String id, ApplyResult result) {
        return "ev=tuning.preset id=" + safe(id)
                + " unknown=" + result.unknown
                + " applied=" + result.applied.size()
                + " failed=" + result.failed.size()
                + " failed_keys=" + failedKeys(result);
    }

    public static String resetEventLine(ApplyResult result) {
        return "ev=tuning.reset"
                + " applied=" + result.applied.size()
                + " failed=" + result.failed.size()
                + " failed_keys=" + failedKeys(result);
    }

    private static String failedKeys(ApplyResult result) {
        if (result.failed.isEmpty()) return "-";
        StringBuilder out = new StringBuilder();
        for (String key : result.failed) {
            if (out.length() > 0) out.append(',');
            out.append(key);
        }
        return out.toString();
    }

    private static String safe(String value) {
        return value == null ? "-" : value;
    }
}
