package ru.betterkb.mobile.settings.variant;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.betterkb.mobile.settings.TuningParam;

/**
 * Pure helpers for the variant A tuning screen. All values come from the real
 * TuningCatalog / Engine tuning snapshot; family controls express their value
 * as a bounded offset from catalog defaults so presets and manual edits never
 * invent state outside the backend.
 */
final class VariantATuning {
    static final String PROFILE_STRICT = "strict";
    static final String PROFILE_BALANCED = "balanced";
    static final String PROFILE_RELAXED = "relaxed";
    static final String PROFILE_CUSTOM = "custom";

    static final String FAMILY_CONFIDENCE = "confidence";
    static final String FAMILY_EVIDENCE = "evidence";
    static final String FAMILY_MARGIN = "margin";

    static final String KEY_SHORT_LEN = "calibration.short_max_len";
    static final String KEY_MEDIUM_LEN = "calibration.medium_max_len";
    static final String KEY_LONG_LEN = "calibration.long_max_len";
    static final String KEY_RELIEF_ELONG_CONF = "calibration.elongation_confidence_relief";
    static final String KEY_RELIEF_USER_CONF = "calibration.user_confidence_relief";
    static final String KEY_RELIEF_ELONG_MARGIN = "calibration.elongation_margin_relief";

    interface Setter {
        boolean set(String key, double value);
    }

    static final class FamilySnapshot {
        final int count;
        final double minOffset;
        final double maxOffset;
        final double averageOffset;
        final double averageValue;
        final double defaultMin;
        final double defaultMax;
        final double currentMin;
        final double currentMax;
        final boolean uniformOffset;
        final boolean empty;

        FamilySnapshot(int count, double minOffset, double maxOffset, double averageOffset,
                double averageValue, double defaultMin, double defaultMax,
                double currentMin, double currentMax, boolean uniformOffset, boolean empty) {
            this.count = count;
            this.minOffset = minOffset;
            this.maxOffset = maxOffset;
            this.averageOffset = averageOffset;
            this.averageValue = averageValue;
            this.defaultMin = defaultMin;
            this.defaultMax = defaultMax;
            this.currentMin = currentMin;
            this.currentMax = currentMax;
            this.uniformOffset = uniformOffset;
            this.empty = empty;
        }
    }

    private VariantATuning() {
    }

    static List<TuningParam> family(List<TuningParam> catalog, String family) {
        if (catalog == null || family == null) return Collections.emptyList();
        String prefix = family + "_";
        List<TuningParam> out = new ArrayList<>();
        for (TuningParam p : catalog) {
            if (p == null) continue;
            if ("calibration".equals(p.group) && p.subgroup != null
                    && p.subgroup.startsWith(prefix)) {
                out.add(p);
            }
        }
        return Collections.unmodifiableList(out);
    }

    static TuningParam find(List<TuningParam> catalog, String key) {
        if (catalog == null || key == null) return null;
        for (TuningParam p : catalog) {
            if (p != null && key.equals(p.key)) return p;
        }
        return null;
    }

    static double valueFor(TuningParam p, Map<String, Double> values) {
        if (p == null) return 0.0;
        Double current = values == null ? null : values.get(p.key);
        return current == null ? p.defaultValue : current;
    }

    static FamilySnapshot snapshot(List<TuningParam> family, Map<String, Double> values) {
        if (family == null || family.isEmpty()) {
            return new FamilySnapshot(0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                    true, true);
        }
        double offsetSum = 0.0;
        double valueSum = 0.0;
        double defaultMin = Double.POSITIVE_INFINITY;
        double defaultMax = Double.NEGATIVE_INFINITY;
        double currentMin = Double.POSITIVE_INFINITY;
        double currentMax = Double.NEGATIVE_INFINITY;
        // Safe offset range must satisfy every member's own bounds:
        // lower edge = max(min - default), upper edge = min(max - default).
        double allowedMin = Double.NEGATIVE_INFINITY;
        double allowedMax = Double.POSITIVE_INFINITY;
        for (TuningParam p : family) {
            if (p == null) continue;
            allowedMin = Math.max(allowedMin, p.minValue - p.defaultValue);
            allowedMax = Math.min(allowedMax, p.maxValue - p.defaultValue);
            defaultMin = Math.min(defaultMin, p.defaultValue);
            defaultMax = Math.max(defaultMax, p.defaultValue);
            double current = valueFor(p, values);
            offsetSum += current - p.defaultValue;
            valueSum += current;
            currentMin = Math.min(currentMin, current);
            currentMax = Math.max(currentMax, current);
        }
        int count = family.size();
        double averageOffset = count == 0 ? 0.0 : offsetSum / count;
        double averageValue = count == 0 ? 0.0 : valueSum / count;
        boolean uniform = true;
        for (TuningParam p : family) {
            if (p == null) continue;
            double offset = valueFor(p, values) - p.defaultValue;
            if (Math.abs(offset - averageOffset) > 0.0006) {
                uniform = false;
                break;
            }
        }
        if (!Double.isFinite(allowedMin)) allowedMin = 0.0;
        if (!Double.isFinite(allowedMax)) allowedMax = 0.0;
        if (allowedMax < allowedMin) allowedMax = allowedMin;
        return new FamilySnapshot(count, allowedMin, allowedMax, averageOffset,
                averageValue, defaultMin, defaultMax, currentMin, currentMax,
                uniform, false);
    }

    static double roundValue(TuningParam p, double value) {
        if (p == null) return value;
        if (p.isInt()) return Math.rint(p.clamp(value));
        double rounded = Math.rint(value * 1000.0) / 1000.0;
        return p.clamp(rounded);
    }

    static int applyOffset(List<TuningParam> family, double offset, Setter setter) {
        if (family == null || family.isEmpty()) return 0;
        if (setter == null) return family.size();
        int failed = 0;
        for (TuningParam p : family) {
            if (p == null) continue;
            double target = roundValue(p, p.defaultValue + offset);
            boolean ok;
            try {
                ok = setter.set(p.key, target);
            } catch (RuntimeException ex) {
                ok = false;
            }
            if (!ok) failed++;
        }
        return failed;
    }

    static String combinedProfile(String calibrationPreset, String booleanPreset) {
        String cal = calibrationPreset == null ? "" : calibrationPreset.trim();
        String bool = booleanPreset == null ? "" : booleanPreset.trim();
        if (cal.equals(bool) && isPresetId(cal)) return cal;
        if (cal.isEmpty() && isPresetId(bool)) return bool;
        return PROFILE_CUSTOM;
    }

    static boolean isPresetId(String id) {
        return PROFILE_STRICT.equals(id) || PROFILE_BALANCED.equals(id)
                || PROFILE_RELAXED.equals(id);
    }

    static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    static String formatValue(TuningParam p, double value) {
        if (p != null && p.isInt()) return String.valueOf(Math.round(value));
        return formatRatio(value);
    }

    static String formatRatio(double value) {
        double rounded2 = Math.rint(value * 100.0) / 100.0;
        if (Math.abs(rounded2 - value) < 0.0005) {
            return String.format(Locale.ROOT, "%.2f", value);
        }
        return String.format(Locale.ROOT, "%.3f", value);
    }

    static String formatOffset(double value) {
        if (Math.abs(value) < 0.0005) return "0.000";
        return String.format(Locale.ROOT, "%+.3f", value);
    }

    static String formatStep(double step) {
        if (Math.abs(step - Math.rint(step)) < 0.000001) {
            return String.valueOf(Math.round(step));
        }
        return formatRatio(step);
    }
}
