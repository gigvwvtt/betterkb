package ru.betterkb.mobile.ui;

import java.util.Locale;

/**
 * Pure-Java key label typography policy. Adaptive keeps the original
 * height-dependent sizing; fixed modes use stable dp bases and clamp to each
 * key's inner rect so large labels never spill outside their keycap.
 */
public final class KeyboardTextSize {
    public static final String PREFS_KEY = "key_text_size";
    public static final String ADAPTIVE = "adaptive";
    public static final String SMALL = "small";
    public static final String LARGE = "large";
    public static final String XLARGE = "xlarge";
    public static final String DEFAULT = ADAPTIVE;
    public static final String[] KEYS = {ADAPTIVE, SMALL, LARGE, XLARGE};

    public static final float SMALL_FACTOR = 0.62f;
    public static final float LARGE_FACTOR = 1.12f;
    public static final float XLARGE_FACTOR = 1.35f;
    public static final float MAX_HEIGHT_FRACTION = 0.86f;
    public static final float HINT_MAX_HEIGHT_FRACTION = 0.42f;

    private static final float LETTER_BASE_DP = 24f;
    private static final float PUNCT_BASE_DP = 22f;
    private static final float SPACE_BASE_DP = 13f;
    private static final float ACTION_TEXT_BASE_DP = 16f;
    private static final float DEFAULT_WIDE_DP = 18f;
    private static final float DEFAULT_NARROW_DP = 21f;
    private static final float HINT_BASE_DP = 11f;
    private static final float ACCENT_BASE_DP = 21f;

    private KeyboardTextSize() {}

    public static String normalize(String value) {
        if (value == null) return DEFAULT;
        String v = value.trim().toLowerCase(Locale.ROOT);
        if ("small".equals(v) || "s".equals(v)) return SMALL;
        if ("large".equals(v) || "big".equals(v) || "always_large".equals(v)
                || "always large".equals(v)) {
            return LARGE;
        }
        if ("xlarge".equals(v) || "xl".equals(v) || "extra_large".equals(v)
                || "extra large".equals(v)) {
            return XLARGE;
        }
        return ADAPTIVE;
    }

    /** Accepts the normalized keys returned by {@link #normalize(String)}. */
    public static boolean isAdaptive(String mode) {
        return !SMALL.equals(mode) && !LARGE.equals(mode) && !XLARGE.equals(mode);
    }

    public static float scale(String mode) {
        if (SMALL.equals(mode)) return SMALL_FACTOR;
        if (LARGE.equals(mode)) return LARGE_FACTOR;
        if (XLARGE.equals(mode)) return XLARGE_FACTOR;
        return 1f;
    }

    public static float letterSizePx(String mode, float density, float rectHeightPx) {
        if (!isAdaptive(mode)) {
            return clampHeight(LETTER_BASE_DP * density * scale(mode),
                    rectHeightPx, MAX_HEIGHT_FRACTION);
        }
        return Math.min(24f * density, rectHeightPx * 0.50f);
    }

    public static float punctuationSizePx(String mode, float density, float rectHeightPx) {
        if (!isAdaptive(mode)) {
            return clampHeight(PUNCT_BASE_DP * density * scale(mode),
                    rectHeightPx, MAX_HEIGHT_FRACTION);
        }
        return 22f * density;
    }

    public static float spaceSizePx(String mode, float density, float rectHeightPx) {
        if (!isAdaptive(mode)) {
            return clampHeight(SPACE_BASE_DP * density * scale(mode),
                    rectHeightPx, MAX_HEIGHT_FRACTION);
        }
        return 13f * density;
    }

    public static float actionTextSizePx(String mode, float density, float rectHeightPx) {
        if (!isAdaptive(mode)) {
            return clampHeight(ACTION_TEXT_BASE_DP * density * scale(mode),
                    rectHeightPx, MAX_HEIGHT_FRACTION);
        }
        return 16f * density;
    }

    public static float defaultSizePx(String mode, float density, float keyWidthUnits,
                                      float rectHeightPx) {
        float baseDp = keyWidthUnits > 60f ? DEFAULT_WIDE_DP : DEFAULT_NARROW_DP;
        if (!isAdaptive(mode)) {
            return clampHeight(baseDp * density * scale(mode),
                    rectHeightPx, MAX_HEIGHT_FRACTION);
        }
        return baseDp * density;
    }

    public static float hintSizePx(String mode, float density, float rectHeightPx) {
        if (!isAdaptive(mode)) {
            return clampHeight(HINT_BASE_DP * density * scale(mode),
                    rectHeightPx, HINT_MAX_HEIGHT_FRACTION);
        }
        return 11f * density;
    }

    public static float accentSizePx(String mode, float density, float cellHeightPx) {
        if (!isAdaptive(mode)) {
            return clampHeight(ACCENT_BASE_DP * density * scale(mode),
                    cellHeightPx, MAX_HEIGHT_FRACTION);
        }
        return 21f * density;
    }

    /** Keeps a requested text size within the fraction of the inner rect height. */
    public static float clampHeight(float requestedPx, float rectHeightPx, float maxFraction) {
        if (requestedPx <= 0f || rectHeightPx <= 0f || maxFraction <= 0f) return 0f;
        return Math.min(requestedPx, rectHeightPx * maxFraction);
    }

    /** Shrinks a requested size proportionally when its rendered width exceeds maxWidthPx. */
    public static float clampWidth(float requestedPx, float measuredWidthPx, float maxWidthPx) {
        if (requestedPx <= 0f) return 0f;
        if (measuredWidthPx <= 0f || maxWidthPx <= 0f) return requestedPx;
        if (measuredWidthPx <= maxWidthPx) return requestedPx;
        return requestedPx * (maxWidthPx / measuredWidthPx);
    }
}
