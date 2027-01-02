package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.List;

import ru.betterkb.mobile.settings.TunerStatus;
import ru.betterkb.mobile.settings.TuningCatalog;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;

public class TuningBackendTest {
    private static void skipLayoutLoad(EngineState state) throws Exception {
        Field lang = EngineState.class.getDeclaredField("layoutLang");
        lang.setAccessible(true);
        lang.set(state, state.lang);
        Field mode = EngineState.class.getDeclaredField("layoutMode");
        mode.setAccessible(true);
        mode.set(state, state.mode);
        Field phonetic = EngineState.class.getDeclaredField("layoutPhonetic");
        phonetic.setAccessible(true);
        phonetic.set(state, state.phonetic);
    }

    private static String stateJson(boolean incognito, boolean withTuning) {
        String tuning = withTuning
                ? ",\"tuning\":{\"preset\":\"strict\",\"values\":{"
                    + "\"calibration.short_max_len\":5,"
                    + "\"calibration.confidence_oov.ru.short\":0.35},"
                    + "\"tuner\":{\"enabled\":true,\"accepted_corrections\":7,"
                    + "\"manual_picks\":2,\"undos\":1,\"reverts\":1,"
                    + "\"backspaces_after_commit\":3,\"window_signals\":14,"
                    + "\"total_signals\":20,\"decay_steps\":1,\"applies\":2,"
                    + "\"last_delta_milli\":-10}}"
                : "";
        return "{\"incognito\":" + incognito
                + ",\"settings\":{\"context_model\":false}" + tuning + "}";
    }

    @Test
    public void tuningCatalogParsesTypedMetadataAndBounds() {
        String json = "{\"schema\":\"betterkb.tuning.catalog.v1\",\"params\":["
                + "{\"key\":\"calibration.short_max_len\",\"kind\":\"int\","
                + "\"group\":\"calibration\",\"subgroup\":\"lengths\",\"lang\":\"\","
                + "\"bucket\":\"short\",\"unit\":\"chars\",\"step\":1,"
                + "\"default\":4,\"min\":3,\"max\":6,"
                + "\"label\":\"Short bucket max length\",\"description\":\"desc\"},"
                + "{\"key\":\"calibration.confidence_oov.ru.short\",\"kind\":\"float\","
                + "\"group\":\"calibration\",\"subgroup\":\"confidence_oov\",\"lang\":\"ru\","
                + "\"bucket\":\"short\",\"unit\":\"ratio\",\"step\":0.001,"
                + "\"default\":0.3,\"min\":0.2,\"max\":0.7,"
                + "\"label\":\"Confidence\",\"description\":\"floor\"},"
                + "{\"key\":\"broken\",\"kind\":\"weird\",\"default\":1,\"min\":0,\"max\":2},"
                + "{\"key\":\"badbounds\",\"kind\":\"int\",\"default\":1,\"min\":5,\"max\":2}"
                + "]}";
        TuningCatalog catalog = TuningCatalog.parse(json);
        assertEquals(2, catalog.parameters().size());
        TuningParam length = catalog.param("calibration.short_max_len");
        assertNotNull(length);
        assertTrue(length.isInt());
        assertFalse(length.isFloat());
        assertEquals("calibration", length.group);
        assertEquals("lengths", length.subgroup);
        assertEquals("chars", length.unit);
        assertEquals(4.0, length.defaultValue, 0.0001);
        assertEquals(3.0, length.minValue, 0.0001);
        assertEquals(6.0, length.maxValue, 0.0001);
        assertEquals("Short bucket max length", length.label);
        assertEquals("desc", length.description);
        assertEquals(6.0, length.clamp(99.0), 0.0001);
        assertEquals(5.0, length.clamp(4.6), 0.0001);
        assertEquals(4.0, length.clamp(Double.NaN), 0.0001);

        TuningParam floor = catalog.param("calibration.confidence_oov.ru.short");
        assertNotNull(floor);
        assertTrue(floor.isFloat());
        assertEquals("ru", floor.lang);
        assertEquals("short", floor.bucket);
        assertEquals(0.3, floor.defaultValue, 0.0001);
        assertEquals(0.001, floor.step, 0.0000001);
        assertNull(catalog.param("broken"));
        assertNull(catalog.param("badbounds"));
        assertTrue(TuningCatalog.parse("not json").isEmpty());
        assertTrue(TuningCatalog.parse("{\"params\":null}").isEmpty());
        assertTrue(TuningCatalog.parse(null).isEmpty());
    }

    @Test
    public void tunerStatusParsesCountersAndEnforcesPrivacyPolicy() throws Exception {
        String json = "{\"enabled\":true,\"accepted_corrections\":7,"
                + "\"manual_picks\":2,\"undos\":1,\"reverts\":1,"
                + "\"backspaces_after_commit\":3,\"window_signals\":14,"
                + "\"total_signals\":20,\"decay_steps\":1,\"applies\":2,"
                + "\"last_delta_milli\":-10}";
        TunerStatus status = TunerStatus.fromJson(new org.json.JSONObject(json));
        assertTrue(status.enabled);
        assertEquals(7, status.acceptedCorrections);
        assertEquals(2, status.manualPicks);
        assertEquals(3, status.backspacesAfterCommit);
        assertEquals(9, status.positiveSignals());
        assertEquals(5, status.negativeSignals());
        assertEquals(14, status.sampleSize());
        assertEquals(-10, status.lastDeltaMilli);

        TunerStatus off = TunerStatus.defaults();
        assertFalse(off.enabled);
        assertEquals(0, off.sampleSize());
        assertTrue(TunerStatus.allowsSignalCollection(true, true, false));
        assertFalse(TunerStatus.allowsSignalCollection(false, true, false));
        assertFalse(TunerStatus.allowsSignalCollection(true, false, false));
        assertFalse(TunerStatus.allowsSignalCollection(true, true, true));

        // Native counters are never negative; malformed values clamp safely.
        TunerStatus clamped = TunerStatus.fromJson(
                new org.json.JSONObject("{\"accepted_corrections\":-5}"));
        assertEquals(0, clamped.acceptedCorrections);
        assertFalse(clamped.enabled);
    }

    @Test
    public void engineStateParsesTuningSnapshotAndLegacyStatesFallBack() throws Exception {
        EngineState state = new EngineState();
        skipLayoutLoad(state);
        state.applyFull(stateJson(true, true), null);
        assertTrue(state.incognito);
        assertFalse(state.settings.get("context_model"));
        assertEquals("strict", state.tuningPreset);
        assertEquals(2, state.tuningValues.size());
        assertEquals(5.0, state.tuningValues.get("calibration.short_max_len"), 0.0001);
        assertEquals(0.35,
                state.tuningValues.get("calibration.confidence_oov.ru.short"), 0.0001);
        assertTrue(state.tuner.enabled);
        assertEquals(7, state.tuner.acceptedCorrections);
        assertEquals(3, state.tuner.backspacesAfterCommit);
        assertEquals(2, state.tuner.applies);
        assertEquals(-10, state.tuner.lastDeltaMilli);

        EngineState legacy = new EngineState();
        skipLayoutLoad(legacy);
        legacy.applyFull(stateJson(false, false), null);
        assertTrue(legacy.tuningValues.isEmpty());
        assertEquals("", legacy.tuningPreset);
        assertFalse(legacy.tuner.enabled);
        assertEquals(0, legacy.tuner.sampleSize());
        assertFalse(legacy.incognito);
    }

    @Test
    public void engineStateParsesAutocorrectFeaturesAndLegacyDefaults() throws Exception {
        String json = "{\"tuning\":{\"preset\":\"balanced\","
                + "\"feature_profile\":\"safe\","
                + "\"features\":{\"deep_scan\":false,\"known_weak_kept\":true,"
                + "\"verb_guard\":true,\"ru_yo_fold\":false},"
                + "\"values\":{},\"tuner\":{}}}";
        EngineState state = new EngineState();
        skipLayoutLoad(state);
        state.applyFull(json, null);
        assertEquals("safe", state.autocorrectFeatureProfile);
        assertEquals(Boolean.FALSE, state.tuningFeatures.get("deep_scan"));
        assertEquals(Boolean.TRUE, state.tuningFeatures.get("known_weak_kept"));
        assertEquals(Boolean.TRUE, state.tuningFeatures.get("verb_guard"));
        assertEquals(Boolean.FALSE, state.tuningFeatures.get("ru_yo_fold"));

        EngineState legacy = new EngineState();
        skipLayoutLoad(legacy);
        legacy.applyFull("{\"tuning\":{\"preset\":\"balanced\",\"values\":{},\"tuner\":{}}}", null);
        assertEquals("", legacy.autocorrectFeatureProfile);
        assertTrue(legacy.tuningFeatures.isEmpty());
    }

    @Test
    public void engineStateParsesAutocorrectRuntimeConfigAndDefaults() throws Exception {
        String json = "{\"tuning\":{\"preset\":\"balanced\","
                + "\"scoring_mode\":\"unified\",\"scoring_variant\":\"evshort2\","
                + "\"guard\":\"oov_ratio_1_25\",\"values\":{},\"tuner\":{}}}";
        EngineState state = new EngineState();
        skipLayoutLoad(state);
        state.applyFull(json, null);
        assertEquals("unified", state.autocorrectScoringMode);
        assertEquals("evshort2", state.autocorrectScoringVariant);
        assertEquals("oov_ratio_1_25", state.autocorrectGuard);

        EngineState legacy = new EngineState();
        skipLayoutLoad(legacy);
        legacy.applyFull("{\"tuning\":{\"preset\":\"balanced\",\"values\":{},\"tuner\":{}}}", null);
        assertEquals("", legacy.autocorrectScoringMode);
        assertEquals("", legacy.autocorrectScoringVariant);
        assertEquals("", legacy.autocorrectGuard);
        assertEquals("legacy",
                ru.betterkb.mobile.settings.AutocorrectRuntimeSettings
                        .normalizeMode(legacy.autocorrectScoringMode));
        assertEquals("default",
                ru.betterkb.mobile.settings.AutocorrectRuntimeSettings
                        .normalizeVariant(legacy.autocorrectScoringVariant));
        assertEquals("off",
                ru.betterkb.mobile.settings.AutocorrectRuntimeSettings
                        .normalizeGuard(legacy.autocorrectGuard));
    }

    @Test
    public void privacyFlagsAndDeferredClipboardStayOutsideTuningPresets() {
        for (String key : TuningSettings.KEYS) {
            String lower = key.toLowerCase();
            assertFalse(key, lower.contains("incognito"));
            assertFalse(key, lower.contains("clipboard"));
        }
        assertFalse(TuningSettings.KEYS.contains("flag_haptic_ticks"));
        assertFalse(TuningSettings.presetValues(TuningSettings.PRESET_STRICT)
                .containsKey("clipboard_suggestions"));
        assertFalse(TuningSettings.presetValues(TuningSettings.PRESET_RELAXED)
                .containsKey("clipboard_suggestions"));
        assertNull(TuningSettings.defaultValue("clipboard_suggestions"));
    }
}
