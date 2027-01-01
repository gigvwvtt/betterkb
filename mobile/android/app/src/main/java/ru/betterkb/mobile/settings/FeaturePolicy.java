package ru.betterkb.mobile.settings;

import java.util.Map;

/**
 * Separates stable product behavior from debug-only experiments. Release builds
 * ignore persisted experimental flag values and always ship the selected winner.
 */
public final class FeaturePolicy {
    public static final String EMOJI_SEARCH_OFF = "off";
    public static final String EMOJI_SEARCH_SPLIT = "split";
    public static final String EMOJI_SEARCH_ROW = "row";
    public static final String RELEASE_EMOJI_SEARCH_MODE = EMOJI_SEARCH_ROW;

    public static final String FLAG_EMOJI_SPLIT = "flag_emoji_search_split";
    public static final String FLAG_EMOJI_ROW = "flag_emoji_search_row";

    private FeaturePolicy() {}

    /**
     * Engine-level autocorrect feature overrides are debug-only. Release
     * keeps the default balanced mechanics and ignores imported overrides.
     */
    public static boolean allowAutocorrectExperiments(boolean debug) {
        return debug;
    }

    /**
     * Returns the emoji search mode for the current build.
     * Release ignores persisted flags and always uses the selected winner;
     * debug lets developers compare the split and row experiments.
     */
    public static String emojiSearchMode(Map<String, Boolean> settings, boolean debug) {
        if (!debug) return RELEASE_EMOJI_SEARCH_MODE;
        if (settings != null) {
            if (Boolean.TRUE.equals(settings.get(FLAG_EMOJI_SPLIT))) return EMOJI_SEARCH_SPLIT;
            if (Boolean.TRUE.equals(settings.get(FLAG_EMOJI_ROW))) return EMOJI_SEARCH_ROW;
        }
        return EMOJI_SEARCH_OFF;
    }
}
