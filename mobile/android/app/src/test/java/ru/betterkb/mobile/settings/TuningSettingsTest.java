package ru.betterkb.mobile.settings;

import ru.betterkb.mobile.settings.tuning.TuningToggleGroups;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TuningSettingsTest {
    private static File repoRoot() {
        File dir = new File(System.getProperty("user.dir")).getAbsoluteFile();
        while (dir != null) {
            if (new File(dir, "pkg/kb/config/settings.blood").isFile()) return dir;
            dir = dir.getParentFile();
        }
        throw new AssertionError("repository root not found from "
                + System.getProperty("user.dir"));
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static Set<String> parseBoolKeys(String blood) {
        int start = blood.indexOf("pub const BOOL_KEYS");
        int open = start < 0 ? -1 : blood.indexOf("= [", start);
        int end = open < 0 ? -1 : blood.indexOf("]", open);
        assertTrue("BOOL_KEYS block missing", start >= 0 && end > open);
        Set<String> keys = new HashSet<>();
        Matcher m = Pattern.compile("\"([A-Za-z0-9_]+)\"").matcher(
                blood.substring(open, end));
        while (m.find()) keys.add(m.group(1));
        return keys;
    }

    private static TuningSettings.Setter putter(Map<String, Boolean> target) {
        return (key, value) -> {
            target.put(key, value);
            return true;
        };
    }

    private static Map<String, Boolean> parseBloodDefaults(String blood) {
        int start = blood.indexOf("pub fn defaults() -> Settings {");
        int end = blood.indexOf("\n}", start);
        assertTrue("defaults block missing", start >= 0 && end > start);
        Map<String, Boolean> out = new HashMap<>();
        Matcher m = Pattern.compile("(?m)^\\s+(\\w+): (true|false),\\s*$").matcher(
                blood.substring(start, end));
        while (m.find()) out.put(m.group(1), "true".equals(m.group(2)));
        assertFalse(out.isEmpty());
        return out;
    }

    private static String bloodFieldName(String key) {
        switch (key) {
            case "autoCapsBox": return "auto_caps";
            case "swipeLeft": return "swipe_left";
            case "swipeRightToAddSpace": return "swipe_right_add_space";
            case "holdSwipeDelete": return "hold_swipe_delete";
            case "doubleSpaceTapAddsPunctuation": return "double_space_period";
            case "multipleSpaceTapAddsPunctuation": return "multiple_space_punct";
            case "auto_correct": return "autocorrect";
            default: return key;
        }
    }

    private static Set<String> parseUiEngineToggles() throws IOException {
        Set<String> keys = new HashSet<>();
        keys.addAll(Arrays.asList(TuningToggleGroups.CORRECTIONS));
        keys.addAll(Arrays.asList(TuningToggleGroups.SPACES));
        keys.addAll(Arrays.asList(TuningToggleGroups.HINTS));
        keys.addAll(Arrays.asList(TuningToggleGroups.PRIVACY));
        keys.addAll(Arrays.asList(TuningToggleGroups.PRECISION));
        keys.addAll(Arrays.asList(TuningToggleGroups.GESTURES));
        for (String relative : new String[]{
                "settings/tuning/TuningTextSection.java",
                "settings/tuning/TuningParamsSection.java",
                "settings/gestures/GesturesController.java"}) {
            String text = read(new File(repoRoot(),
                    "mobile/android/app/src/main/java/ru/betterkb/mobile/" + relative));
            assertTrue(relative + " must consume TuningToggleGroups",
                    text.contains("TuningToggleGroups."));
        }
        return keys;
    }

    @Test
    public void catalogCoversBloodBoolKeysAndAndroidDefaults() throws IOException {
        String blood = read(new File(repoRoot(), "pkg/kb/config/settings.blood"));
        Set<String> boolKeys = parseBoolKeys(blood);
        Map<String, Boolean> bloodDefaults = parseBloodDefaults(blood);
        assertEquals(19, TuningSettings.KEYS.size());
        assertEquals(new HashSet<>(TuningSettings.KEYS).size(), TuningSettings.KEYS.size());
        for (String key : TuningSettings.KEYS) {
            assertTrue("catalog key missing from settings.blood: " + key,
                    boolKeys.contains(key));
            String field = bloodFieldName(key);
            assertTrue("default missing from settings.blood: " + field,
                    bloodDefaults.containsKey(field));
            if ("autoCapsBox".equals(key)) {
                // EngineHolder migration turns autoCapsBox off once on first launch.
                assertEquals(Boolean.FALSE, TuningSettings.defaultValue(key));
                assertEquals(Boolean.TRUE, bloodDefaults.get(field));
            } else {
                assertEquals("default mismatch for " + key,
                        bloodDefaults.get(field), TuningSettings.defaultValue(key));
            }
        }
        assertTrue(TuningSettings.isTuningKey("context_model"));
        assertFalse(TuningSettings.isTuningKey("clipboard_suggestions"));
        assertTrue("legacy Blood bool key stays for state compatibility",
                boolKeys.contains("clipboard_suggestions"));
        assertFalse(TuningSettings.isTuningKey("flag_haptic_ticks"));
        assertFalse(TuningSettings.isTuningKey("theme"));
    }

    @Test
    public void uiEngineTogglesAreCatalogKeysAndAllCatalogKeysAreExposed() throws IOException {
        Set<String> exposed = parseUiEngineToggles();
        assertFalse("no addEngineToggle controls found", exposed.isEmpty());
        assertTrue(exposed.contains("context_model"));
        assertFalse("deferred clipboard_suggestions toggle must stay hidden",
                exposed.contains("clipboard_suggestions"));
        assertTrue(exposed.contains("auto_learn"));
        assertTrue(exposed.contains("incognito"));
        Set<String> exposedCatalog = new HashSet<>(exposed);
        exposedCatalog.remove("incognito");
        assertEquals(new HashSet<>(TuningSettings.KEYS), exposedCatalog);
        String blood = read(new File(repoRoot(), "pkg/kb/config/settings.blood"));
        Set<String> boolKeys = parseBoolKeys(blood);
        for (String key : exposedCatalog) {
            assertTrue("UI toggle not in settings.blood: " + key, boolKeys.contains(key));
        }
    }

    @Test
    public void balancedPresetMatchesDefaultsAndPresetsOnlyTouchPresetKeys() {
        assertEquals(Arrays.asList(TuningSettings.PRESET_STRICT,
                TuningSettings.PRESET_BALANCED, TuningSettings.PRESET_RELAXED),
                TuningSettings.presetIds());
        Map<String, Boolean> balanced = TuningSettings.presetValues(
                TuningSettings.PRESET_BALANCED);
        assertNotNull(balanced);
        assertEquals(new HashSet<>(TuningSettings.PRESET_KEYS), balanced.keySet());
        for (String key : TuningSettings.PRESET_KEYS) {
            assertEquals("balanced differs from default for " + key,
                    TuningSettings.defaultValue(key), balanced.get(key));
        }

        Map<String, Boolean> engine = new LinkedHashMap<>();
        for (String key : TuningSettings.KEYS) {
            engine.put(key, !TuningSettings.defaultValue(key));
        }
        engine.put("swipe_typing", false);
        engine.put("flag_haptic_ticks", true);
        TuningSettings.ApplyResult result = TuningSettings.applyPreset(
                TuningSettings.PRESET_BALANCED, putter(engine));
        assertTrue(result.ok());
        assertEquals(TuningSettings.PRESET_KEYS.size(), result.applied.size());
        assertEquals(0, result.failed.size());
        for (String key : TuningSettings.PRESET_KEYS) {
            assertEquals("balanced did not restore " + key,
                    TuningSettings.defaultValue(key), engine.get(key));
        }
        assertEquals(Boolean.FALSE, engine.get("swipe_typing"));
        assertEquals(Boolean.TRUE, engine.get("flag_haptic_ticks"));
        assertEquals(Boolean.TRUE, engine.get("record_gestures"));
    }

    @Test
    public void strictAndRelaxedApplyDocumentedSubsetValues() {
        Map<String, Boolean> strict = new LinkedHashMap<>();
        for (String key : TuningSettings.KEYS) strict.put(key, true);
        strict.put("flag_haptic_ticks", true);
        TuningSettings.ApplyResult strictResult = TuningSettings.applyPreset(
                TuningSettings.PRESET_STRICT, putter(strict));
        assertTrue(strictResult.ok());
        assertEquals(TuningSettings.presetValues(TuningSettings.PRESET_STRICT),
                valuesOf(strict, TuningSettings.PRESET_KEYS));
        assertEquals(Boolean.TRUE, strict.get("auto_correct"));
        assertEquals(Boolean.TRUE, strict.get("autocorrect_after_punctuation"));
        assertEquals(Boolean.TRUE, strict.get("typo_guard"));
        assertEquals(Boolean.TRUE, strict.get("backspace_undo_autocorrection"));
        assertEquals(Boolean.TRUE, strict.get("autoCapsBox"));
        assertEquals(Boolean.FALSE, strict.get("auto_learn"));
        assertEquals(Boolean.FALSE, strict.get("emoji_suggestions"));
        assertFalse(strict.containsKey("clipboard_suggestions"));
        assertFalse(TuningSettings.PRESET_KEYS.contains("clipboard_suggestions"));
        assertEquals(Boolean.TRUE, strict.get("flag_haptic_ticks"));
        assertEquals(Boolean.TRUE, strict.get("record_gestures"));

        Map<String, Boolean> relaxed = new LinkedHashMap<>();
        for (String key : TuningSettings.KEYS) relaxed.put(key, true);
        TuningSettings.ApplyResult relaxedResult = TuningSettings.applyPreset(
                TuningSettings.PRESET_RELAXED, putter(relaxed));
        assertTrue(relaxedResult.ok());
        assertEquals(TuningSettings.presetValues(TuningSettings.PRESET_RELAXED),
                valuesOf(relaxed, TuningSettings.PRESET_KEYS));
        assertEquals(Boolean.TRUE, relaxed.get("auto_correct"));
        assertEquals(Boolean.FALSE, relaxed.get("autocorrect_after_punctuation"));
        assertEquals(Boolean.TRUE, relaxed.get("backspace_undo_autocorrection"));
        assertEquals(Boolean.FALSE, relaxed.get("smart_space"));
        assertEquals(Boolean.FALSE, relaxed.get("doubleSpaceTapAddsPunctuation"));
        assertEquals(Boolean.FALSE, relaxed.get("multipleSpaceTapAddsPunctuation"));
        assertEquals(Boolean.TRUE, relaxed.get("auto_learn"));
        assertEquals(Boolean.FALSE, relaxed.get("autoCapsBox"));
    }

    private static Map<String, Boolean> valuesOf(Map<String, Boolean> source, List<String> keys) {
        Map<String, Boolean> out = new LinkedHashMap<>();
        for (String key : keys) out.put(key, source.get(key));
        return out;
    }

    @Test
    public void resetRestoresTuningDefaultsAndKeepsUnrelatedSettingsAndPrefs() {
        Map<String, Boolean> engine = new LinkedHashMap<>();
        for (String key : TuningSettings.KEYS) {
            engine.put(key, !TuningSettings.defaultValue(key));
        }
        engine.put("flag_haptic_ticks", true);
        engine.put("flag_emoji_search_row", true);
        engine.put("flag_incognito", true);
        engine.put("future_setting", true);

        Map<String, Object> prefs = new LinkedHashMap<>();
        prefs.put("theme", "graphite");
        prefs.put("keyboard_size", "XL");
        prefs.put("data_profile", "private");
        prefs.put("private_dir", "/data/user/0/ru.betterkb.mobile/files/private");
        prefs.put("one_handed_side", "left");
        prefs.put("language", "en");
        prefs.put("sound", false);
        prefs.put("haptic_duration_ms", 42);
        prefs.put("quick_actions", "clipboard");
        Map<String, Object> before = new LinkedHashMap<>(prefs);

        TuningSettings.ApplyResult result = TuningSettings.reset(putter(engine));
        assertTrue(result.ok());
        assertEquals(TuningSettings.KEYS.size(), result.applied.size());
        assertEquals(0, result.failed.size());
        for (String key : TuningSettings.KEYS) {
            assertEquals("reset value mismatch for " + key,
                    TuningSettings.defaultValue(key), engine.get(key));
        }
        assertEquals(Boolean.TRUE, engine.get("flag_haptic_ticks"));
        assertEquals(Boolean.TRUE, engine.get("flag_emoji_search_row"));
        assertEquals(Boolean.TRUE, engine.get("flag_incognito"));
        assertEquals(Boolean.TRUE, engine.get("future_setting"));
        assertEquals(before, prefs);
        for (String key : TuningSettings.KEYS) {
            assertFalse("reset touches non-tuning key " + key,
                    Arrays.asList("theme", "language", "keyboard_size", "data_profile",
                            "private_dir", "one_handed_side", "incognito",
                            "flag_haptic_ticks", "flag_emoji_search_row").contains(key));
        }
    }

    @Test
    public void failuresAreReportedAndEventLinesHaveStableFields() {
        Map<String, Boolean> engine = new LinkedHashMap<>();
        List<String> calls = new ArrayList<>();
        TuningSettings.ApplyResult failed = TuningSettings.applyPreset(
                TuningSettings.PRESET_BALANCED, (key, value) -> {
                    calls.add(key);
                    if ("smart_space".equals(key) || "emoji_suggestions".equals(key)) {
                        return false;
                    }
                    engine.put(key, value);
                    return true;
                });
        assertFalse(failed.ok());
        assertEquals(TuningSettings.PRESET_KEYS.size(), calls.size());
        assertEquals(Arrays.asList("smart_space", "emoji_suggestions"), failed.failed);
        assertEquals(TuningSettings.PRESET_KEYS.size() - 2, failed.applied.size());
        String presetLine = TuningSettings.presetEventLine(
                TuningSettings.PRESET_BALANCED, failed);
        assertTrue(presetLine, presetLine.startsWith("ev=tuning.preset id=balanced"));
        assertTrue(presetLine, presetLine.contains("unknown=false"));
        assertTrue(presetLine, presetLine.contains("applied=10"));
        assertTrue(presetLine, presetLine.contains("failed=2"));
        assertTrue(presetLine, presetLine.contains(
                "failed_keys=smart_space,emoji_suggestions"));

        TuningSettings.ApplyResult thrown = TuningSettings.reset((key, value) -> {
            if ("swipe_typing".equals(key)) throw new IllegalStateException("boom");
            return true;
        });
        assertFalse(thrown.ok());
        assertEquals(1, thrown.failed.size());
        assertEquals("swipe_typing", thrown.failed.get(0));
        String resetLine = TuningSettings.resetEventLine(thrown);
        assertTrue(resetLine, resetLine.startsWith("ev=tuning.reset"));
        assertTrue(resetLine, resetLine.contains("applied=18"));
        assertTrue(resetLine, resetLine.contains("failed=1"));
        assertTrue(resetLine, resetLine.contains("failed_keys=swipe_typing"));

        List<String> unknownCalls = new ArrayList<>();
        TuningSettings.ApplyResult unknown = TuningSettings.applyPreset(
                "nope", (key, value) -> {
                    unknownCalls.add(key);
                    return true;
                });
        assertTrue(unknown.unknown);
        assertFalse(unknown.ok());
        assertTrue(unknownCalls.isEmpty());
        String unknownLine = TuningSettings.presetEventLine("nope", unknown);
        assertTrue(unknownLine, unknownLine.contains("ev=tuning.preset id=nope"));
        assertTrue(unknownLine, unknownLine.contains("unknown=true"));
        assertTrue(unknownLine, unknownLine.contains("applied=0 failed=0 failed_keys=-"));

        TuningSettings.ApplyResult ok = TuningSettings.applyPreset(
                TuningSettings.PRESET_BALANCED, (key, value) -> true);
        assertEquals("ev=tuning.preset id=balanced unknown=false applied=12 failed=0"
                + " failed_keys=-", TuningSettings.presetEventLine(
                TuningSettings.PRESET_BALANCED, ok));
        TuningSettings.ApplyResult resetOk = TuningSettings.reset((key, value) -> true);
        assertEquals("ev=tuning.reset applied=19 failed=0 failed_keys=-",
                TuningSettings.resetEventLine(resetOk));
        assertEquals("state.tuning.preset", TuningSettings.METRIC_PRESET);
        assertEquals("state.tuning.reset", TuningSettings.METRIC_RESET);
        assertEquals("state.tuning.failed", TuningSettings.METRIC_FAILED);
        assertEquals("state.tuning.change", TuningSettings.METRIC_CHANGE);
    }

    @Test
    public void detectPresetMatchesExactPresetKeysAndIgnoresGestureTweaks() {
        Map<String, Boolean> defaults = TuningSettings.defaults();
        assertEquals(TuningSettings.PRESET_BALANCED,
                TuningSettings.detectPreset(defaults));
        Map<String, Boolean> gestureTweak = new LinkedHashMap<>(defaults);
        gestureTweak.put("swipe_typing", !defaults.get("swipe_typing"));
        gestureTweak.put("record_gestures", !defaults.get("record_gestures"));
        assertEquals(TuningSettings.PRESET_BALANCED,
                TuningSettings.detectPreset(gestureTweak));
        assertEquals(TuningSettings.PRESET_STRICT, TuningSettings.detectPreset(
                TuningSettings.presetValues(TuningSettings.PRESET_STRICT)));
        assertEquals(TuningSettings.PRESET_RELAXED, TuningSettings.detectPreset(
                TuningSettings.presetValues(TuningSettings.PRESET_RELAXED)));
        Map<String, Boolean> custom = new LinkedHashMap<>(defaults);
        custom.put("auto_correct", false);
        assertNull(TuningSettings.detectPreset(custom));
        assertEquals(TuningSettings.PRESET_BALANCED,
                TuningSettings.detectPreset(Collections.emptyMap()));
    }

    @Test
    public void withFailedReportsCalibrationFailureWithoutMutatingOriginal() {
        TuningSettings.ApplyResult ok = TuningSettings.applyPreset(
                TuningSettings.PRESET_BALANCED, (key, value) -> true);
        assertTrue(ok.ok());
        TuningSettings.ApplyResult failed = ok.withFailed("calibration");
        assertFalse(failed.ok());
        assertEquals(TuningSettings.PRESET_KEYS.size(), failed.applied.size());
        assertEquals(Collections.singletonList("calibration"), failed.failed);
        assertTrue(ok.ok());
        assertEquals(0, ok.failed.size());
        assertEquals(1, failed.withFailed("calibration").failed.size());
    }
}
