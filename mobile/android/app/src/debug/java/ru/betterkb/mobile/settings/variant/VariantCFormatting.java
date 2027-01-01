package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.SharedPreferences;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.ui.KeyboardSize;

import java.util.Locale;

/** Shared Russian labels and formatting for variant C controls. */
final class VariantCFormatting {
    private VariantCFormatting() {}

    static String sizeLabel(Context c, String key) {
        String normalized = KeyboardSize.normalize(key);
        switch (normalized) {
            case "XXS": return c.getString(R.string.variant_c_size_XXS);
            case "XS": return c.getString(R.string.variant_c_size_XS);
            case "S": return c.getString(R.string.variant_c_size_S);
            case "M": return c.getString(R.string.variant_c_size_M);
            case "M+": return c.getString(R.string.variant_c_size_Mplus);
            case "L": return c.getString(R.string.variant_c_size_L);
            case "XL": return c.getString(R.string.variant_c_size_XL);
            case "XXL": return c.getString(R.string.variant_c_size_XXL);
            default: return normalized;
        }
    }

    static String langLabel(Context c, String lang) {
        return "en".equalsIgnoreCase(lang)
                ? c.getString(R.string.variant_c_lang_en_short)
                : c.getString(R.string.variant_c_lang_ru_short);
    }

    static String presetLabel(Context c, String presetId) {
        if (TuningSettings.PRESET_STRICT.equals(presetId)) {
            return c.getString(R.string.variant_c_preset_strict);
        }
        if (TuningSettings.PRESET_RELAXED.equals(presetId)) {
            return c.getString(R.string.variant_c_preset_relaxed);
        }
        return c.getString(R.string.variant_c_preset_balanced);
    }

    static String currentPresetLabel(Context c, Engine engine) {
        if (engine == null) return c.getString(R.string.variant_c_summary_typing_custom);
        String boolPreset = TuningSettings.detectPreset(engine.settings());
        String calPreset = engine.tuningPreset();
        if (boolPreset != null && boolPreset.equals(calPreset)) {
            return presetLabel(c, boolPreset);
        }
        return c.getString(R.string.variant_c_summary_typing_custom);
    }

    static String currentPresetId(Engine engine) {
        if (engine == null) return null;
        String boolPreset = TuningSettings.detectPreset(engine.settings());
        String calPreset = engine.tuningPreset();
        if (boolPreset != null && boolPreset.equals(calPreset)) return boolPreset;
        return null;
    }

    static String themeName(Context c, SharedPreferences prefs, Engine engine) {
        String pref = prefs.getString("theme", "");
        if (ThemeResolver.isSystem(pref)) return c.getString(R.string.variant_c_theme_system);
        return engine != null ? engine.theme().name : c.getString(R.string.variant_c_theme_system);
    }

    static String formatNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.0005) {
            return String.valueOf((int) Math.rint(value));
        }
        String s = String.format(Locale.US, "%.1f", value);
        return s.replace('.', ',');
    }

    static String formatPercent(double value) {
        double pct = value * 100.0;
        String num;
        if (Math.abs(pct - Math.rint(pct)) < 0.05) {
            num = String.valueOf((int) Math.rint(pct));
        } else {
            num = String.format(Locale.US, "%.1f", pct).replace('.', ',');
        }
        return num + "%";
    }

    static String paramValue(Context c, TuningParam param, double value) {
        if (param == null) return formatNumber(value);
        if (param.isInt()) {
            int v = (int) Math.rint(value);
            if (param.key != null && param.key.endsWith("_max_len")) {
                return c.getString(R.string.variant_c_param_chars, v);
            }
            return String.valueOf(v);
        }
        return formatPercent(value);
    }

    static String rangeValue(TuningParam param, double value) {
        if (param != null && param.isInt()) return formatNumber(value);
        return formatPercent(value);
    }

    static String paramMeta(Context c, TuningParam param) {
        if (param == null) return "";
        return c.getString(R.string.variant_c_param_meta,
                rangeValue(param, param.minValue),
                rangeValue(param, param.maxValue),
                rangeValue(param, param.defaultValue));
    }

    static String paramTitle(Context c, TuningParam param) {
        if (param == null) return "";
        String key = param.key;
        if ("calibration.short_max_len".equals(key)) {
            return c.getString(R.string.variant_c_param_short_max_len);
        }
        if ("calibration.medium_max_len".equals(key)) {
            return c.getString(R.string.variant_c_param_medium_max_len);
        }
        if ("calibration.long_max_len".equals(key)) {
            return c.getString(R.string.variant_c_param_long_max_len);
        }
        if ("calibration.elongation_confidence_relief".equals(key)) {
            return c.getString(R.string.variant_c_param_elongation_confidence_relief);
        }
        if ("calibration.user_confidence_relief".equals(key)) {
            return c.getString(R.string.variant_c_param_user_confidence_relief);
        }
        if ("calibration.elongation_margin_relief".equals(key)) {
            return c.getString(R.string.variant_c_param_elongation_margin_relief);
        }
        String tableRes = tableTitleRes(param.subgroup);
        if (tableRes != 0) {
            String lang = langLabel(c, param.lang);
            String bucket = bucketLabel(c, param.bucket);
            return c.getString(tableRes, lang, bucket);
        }
        return param.label == null || param.label.isEmpty() ? key : param.label;
    }

    static String paramDescription(Context c, TuningParam param) {
        if (param == null) return "";
        switch (param.key) {
            case "calibration.short_max_len":
                return c.getString(R.string.variant_c_param_short_max_len_desc);
            case "calibration.medium_max_len":
                return c.getString(R.string.variant_c_param_medium_max_len_desc);
            case "calibration.long_max_len":
                return c.getString(R.string.variant_c_param_long_max_len_desc);
            case "calibration.elongation_confidence_relief":
                return c.getString(R.string.variant_c_param_elongation_confidence_relief_desc);
            case "calibration.user_confidence_relief":
                return c.getString(R.string.variant_c_param_user_confidence_relief_desc);
            case "calibration.elongation_margin_relief":
                return c.getString(R.string.variant_c_param_elongation_margin_relief_desc);
            default:
                return "";
        }
    }

    private static int tableTitleRes(String subgroup) {
        if (subgroup == null) return 0;
        switch (subgroup) {
            case "confidence_oov": return R.string.variant_c_param_table_confidence_oov;
            case "confidence_known": return R.string.variant_c_param_table_confidence_known;
            case "evidence_oov": return R.string.variant_c_param_table_evidence_oov;
            case "evidence_known": return R.string.variant_c_param_table_evidence_known;
            case "margin_oov": return R.string.variant_c_param_table_margin_oov;
            case "margin_known": return R.string.variant_c_param_table_margin_known;
            default: return 0;
        }
    }

    private static String bucketLabel(Context c, String bucket) {
        if (bucket == null) return "";
        switch (bucket) {
            case "short": return c.getString(R.string.variant_c_bucket_short);
            case "medium": return c.getString(R.string.variant_c_bucket_medium);
            case "long": return c.getString(R.string.variant_c_bucket_long);
            case "extra_long": return c.getString(R.string.variant_c_bucket_extra_long);
            default: return bucket;
        }
    }

    static String primaryTitle(Context c, String key) {
        if (VariantCTuningDemo.KEY_CONFIDENCE.equals(key)) {
            return c.getString(R.string.variant_c_primary_confidence);
        }
        if (VariantCTuningDemo.KEY_EVIDENCE.equals(key)) {
            return c.getString(R.string.variant_c_primary_evidence);
        }
        if (VariantCTuningDemo.KEY_MARGIN.equals(key)) {
            return c.getString(R.string.variant_c_primary_margin);
        }
        return key;
    }

    static String primaryDescription(Context c, String key) {
        if (VariantCTuningDemo.KEY_CONFIDENCE.equals(key)) {
            return c.getString(R.string.variant_c_primary_confidence_desc);
        }
        if (VariantCTuningDemo.KEY_EVIDENCE.equals(key)) {
            return c.getString(R.string.variant_c_primary_evidence_desc);
        }
        if (VariantCTuningDemo.KEY_MARGIN.equals(key)) {
            return c.getString(R.string.variant_c_primary_margin_desc);
        }
        return "";
    }

    static String signedMillis(int value) {
        return value > 0 ? "+" + value : String.valueOf(value);
    }
}
