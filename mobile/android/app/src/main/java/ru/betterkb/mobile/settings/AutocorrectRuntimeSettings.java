package ru.betterkb.mobile.settings;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Stable ids and safe fallbacks for the opt-in runtime autocorrect scoring
 * mode, unified variant and safety guard. Defaults stay Legacy / default /
 * off; unknown persisted values normalize to those defaults.
 */
public final class AutocorrectRuntimeSettings {
    public static final String MODE_LEGACY = "legacy";
    public static final String MODE_UNIFIED = "unified";

    public static final String VARIANT_DEFAULT = "default";
    public static final String VARIANT_EVSHORT2 = "evshort2";

    public static final String GUARD_OFF = "off";

    public static final List<String> MODES = Collections.unmodifiableList(Arrays.asList(
            MODE_LEGACY,
            MODE_UNIFIED));

    /** Variants exposed by the debug Developer UI; engine accepts any valid id. */
    public static final List<String> RUNTIME_VARIANTS = Collections.unmodifiableList(Arrays.asList(
            VARIANT_DEFAULT,
            VARIANT_EVSHORT2));

    public static final List<String> VALID_VARIANTS = Collections.unmodifiableList(Arrays.asList(
            "default",
            "base",
            "lift_lo",
            "lift_hi",
            "lift_margin",
            "lift_spatial",
            "lift_thresh",
            "old_fix",
            "raw_s035",
            "raw_s050",
            "raw_s070",
            "raw_s085",
            "raw_c035_s050",
            "lift_s050",
            "ctxclip_mild_s040",
            "ctxclip_strong_s020",
            "ctxclip_strong_s040",
            "ctxaux_s020",
            "ctxcombo_s020",
            "ctxcombo_s040",
            "evshort2",
            "evshort3",
            "evshort3_far10l7",
            "evshort3_far8l5",
            "evfar10l7",
            "evfar8l5"));

    public static final List<String> GUARDS = Collections.unmodifiableList(Arrays.asList(
            "off",
            "oov_ratio_1_25",
            "oov_ratio_1_5",
            "oov_rival_2",
            "oov_rival_4"));

    private AutocorrectRuntimeSettings() {
    }

    private static String normalize(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isMode(String id) {
        return MODES.contains(normalize(id));
    }

    public static String normalizeMode(String raw) {
        String id = normalize(raw);
        return MODES.contains(id) ? id : MODE_LEGACY;
    }

    public static boolean isVariant(String id) {
        return VALID_VARIANTS.contains(normalize(id));
    }

    public static String normalizeVariant(String raw) {
        String id = normalize(raw);
        return VALID_VARIANTS.contains(id) ? id : VARIANT_DEFAULT;
    }

    public static boolean isGuard(String id) {
        return GUARDS.contains(normalize(id));
    }

    public static String normalizeGuard(String raw) {
        String id = normalize(raw);
        return GUARDS.contains(id) ? id : GUARD_OFF;
    }
}
