package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.betterkb.mobile.settings.TuningParam;

public class VariantATuningTest {
    private static TuningParam param(String key, String kind, String subgroup,
                                     double def, double min, double max) {
        return new TuningParam(key, kind, "calibration", subgroup, "", "",
                "int".equals(kind) ? "chars" : "ratio", def, min, max,
                "int".equals(kind) ? 1.0 : 0.001, key, "");
    }

    private static List<TuningParam> catalog() {
        List<TuningParam> all = new ArrayList<>();
        all.add(param("calibration.short_max_len", "int", "lengths", 4, 3, 6));
        all.add(param("calibration.medium_max_len", "int", "lengths", 7, 4, 10));
        all.add(param("calibration.long_max_len", "int", "lengths", 11, 5, 16));
        all.add(param("calibration.confidence_oov.ru.short", "float", "confidence_oov",
                0.30, 0.20, 0.70));
        all.add(param("calibration.confidence_known.ru.short", "float", "confidence_known",
                0.45, 0.20, 0.70));
        all.add(param("calibration.evidence_oov.ru.short", "float", "evidence_oov",
                0.60, 0.30, 0.95));
        all.add(param("calibration.evidence_known.ru.short", "float", "evidence_known",
                0.65, 0.30, 0.95));
        all.add(param("calibration.margin_oov.ru.short", "float", "margin_oov",
                0.05, 0.0, 0.25));
        all.add(param("calibration.margin_known.ru.short", "float", "margin_known",
                0.015, 0.0, 0.25));
        all.add(param("calibration.elongation_confidence_relief", "float", "reliefs",
                0.02, 0.0, 0.10));
        all.add(param("calibration.user_confidence_relief", "float", "reliefs",
                0.05, 0.0, 0.10));
        return all;
    }

    @Test
    public void familyGroupsThresholdTablesOnly() {
        List<TuningParam> all = catalog();
        List<TuningParam> confidence = VariantATuning.family(all,
                VariantATuning.FAMILY_CONFIDENCE);
        assertEquals(2, confidence.size());
        assertEquals("calibration.confidence_oov.ru.short", confidence.get(0).key);
        assertEquals("calibration.confidence_known.ru.short", confidence.get(1).key);
        List<TuningParam> evidence = VariantATuning.family(all, VariantATuning.FAMILY_EVIDENCE);
        assertEquals(2, evidence.size());
        List<TuningParam> margin = VariantATuning.family(all, VariantATuning.FAMILY_MARGIN);
        assertEquals(2, margin.size());
        assertTrue(VariantATuning.family(all, "nope").isEmpty());
        assertTrue(VariantATuning.family(null, VariantATuning.FAMILY_CONFIDENCE).isEmpty());
        assertEquals("calibration.short_max_len",
                VariantATuning.find(all, "calibration.short_max_len").key);
    }

    @Test
    public void snapshotComputesSafeOffsetRangeAndUniformity() {
        List<TuningParam> all = catalog();
        List<TuningParam> confidence = VariantATuning.family(all,
                VariantATuning.FAMILY_CONFIDENCE);
        Map<String, Double> values = new HashMap<>();
        VariantATuning.FamilySnapshot snap = VariantATuning.snapshot(confidence, values);
        assertFalse(snap.empty);
        assertEquals(2, snap.count);
        // lower edge = max(min - default) = max(-0.10, -0.25) = -0.10
        assertEquals(-0.10, snap.minOffset, 0.0001);
        // upper edge = min(max - default) = min(0.40, 0.25) = 0.25
        assertEquals(0.25, snap.maxOffset, 0.0001);
        assertEquals(0.0, snap.averageOffset, 0.0001);
        assertEquals(0.375, snap.averageValue, 0.0001);
        assertEquals(0.30, snap.defaultMin, 0.0001);
        assertEquals(0.45, snap.defaultMax, 0.0001);
        assertEquals(0.30, snap.currentMin, 0.0001);
        assertEquals(0.45, snap.currentMax, 0.0001);
        assertTrue(snap.uniformOffset);

        values.put("calibration.confidence_oov.ru.short", 0.35);
        values.put("calibration.confidence_known.ru.short", 0.50);
        VariantATuning.FamilySnapshot shifted = VariantATuning.snapshot(confidence, values);
        assertEquals(0.05, shifted.averageOffset, 0.0001);
        assertEquals(0.35, shifted.currentMin, 0.0001);
        assertEquals(0.50, shifted.currentMax, 0.0001);
        assertTrue(shifted.uniformOffset);

        values.put("calibration.confidence_known.ru.short", 0.55);
        VariantATuning.FamilySnapshot mixed = VariantATuning.snapshot(confidence, values);
        assertFalse(mixed.uniformOffset);
        assertEquals(0.075, mixed.averageOffset, 0.0001);
    }

    @Test
    public void applyOffsetUsesCatalogDefaultsClampsAndReportsFailures() {
        List<TuningParam> all = catalog();
        List<TuningParam> confidence = VariantATuning.family(all,
                VariantATuning.FAMILY_CONFIDENCE);
        Map<String, Double> applied = new HashMap<>();
        int failed = VariantATuning.applyOffset(confidence, 0.05,
                (key, value) -> {
                    applied.put(key, value);
                    return true;
                });
        assertEquals(0, failed);
        assertEquals(0.35, applied.get("calibration.confidence_oov.ru.short"), 0.0001);
        assertEquals(0.50, applied.get("calibration.confidence_known.ru.short"), 0.0001);

        applied.clear();
        failed = VariantATuning.applyOffset(confidence, 9.0,
                (key, value) -> {
                    applied.put(key, value);
                    return !"calibration.confidence_known.ru.short".equals(key);
                });
        assertEquals(1, failed);
        assertEquals(0.70, applied.get("calibration.confidence_oov.ru.short"), 0.0001);
        assertEquals(0.70, applied.get("calibration.confidence_known.ru.short"), 0.0001);
        assertEquals(2, VariantATuning.applyOffset(confidence, 0.0, null));
    }

    @Test
    public void combinedProfileRequiresMatchingBooleanAndCalibrationPresets() {
        assertEquals(VariantATuning.PROFILE_STRICT, VariantATuning.combinedProfile(
                "strict", "strict"));
        assertEquals(VariantATuning.PROFILE_BALANCED, VariantATuning.combinedProfile(
                "balanced", "balanced"));
        assertEquals(VariantATuning.PROFILE_CUSTOM, VariantATuning.combinedProfile(
                "strict", "balanced"));
        assertEquals(VariantATuning.PROFILE_CUSTOM, VariantATuning.combinedProfile(
                "custom", "custom"));
        assertEquals(VariantATuning.PROFILE_BALANCED, VariantATuning.combinedProfile(
                "", "balanced"));
        assertEquals(VariantATuning.PROFILE_CUSTOM, VariantATuning.combinedProfile(
                null, "relaxed"));
    }

    @Test
    public void formattingAndRoundingStayHumanReadable() {
        TuningParam length = catalog().get(0);
        TuningParam ratio = catalog().get(3);
        assertEquals("4", VariantATuning.formatValue(length, 4.0));
        assertEquals("0.30", VariantATuning.formatValue(ratio, 0.3));
        assertEquals("0.001", VariantATuning.formatValue(ratio, 0.001));
        assertEquals("0.30", VariantATuning.formatRatio(0.3));
        assertEquals("0.001", VariantATuning.formatRatio(0.001));
        assertEquals("0.000", VariantATuning.formatOffset(0.0));
        assertEquals("+0.050", VariantATuning.formatOffset(0.05));
        assertEquals("-0.090", VariantATuning.formatOffset(-0.09));
        assertEquals("1", VariantATuning.formatStep(1.0));
        assertEquals("0.001", VariantATuning.formatStep(0.001));
        assertEquals(6.0, VariantATuning.roundValue(length, 99.0), 0.0001);
        assertEquals(5.0, VariantATuning.roundValue(length, 4.6), 0.0001);
        assertEquals(0.355, VariantATuning.roundValue(ratio, 0.3549), 0.0001);
        assertEquals(4.0, VariantATuning.roundValue(length, Double.NaN), 0.0001);
    }
}
