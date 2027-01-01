package ru.betterkb.mobile.settings;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Stable ids for engine-level autocorrect feature switches and profiles.
 *
 * <p>Hard safety guards (word shape, case, digits, URL/path, spatial gate,
 * cost/rank floors, known-valid, prefix, multiword, morphology safety,
 * user-fixed, blocked, incognito and field policy) are never listed here.
 * All four experimental mechanics default on to match current dev behavior.
 */
public final class AutocorrectFeatureSettings {
    public static final String FEATURE_DEEP_SCAN = "deep_scan";
    public static final String FEATURE_KNOWN_WEAK_KEPT = "known_weak_kept";
    public static final String FEATURE_VERB_GUARD = "verb_guard";
    public static final String FEATURE_RU_YO_FOLD = "ru_yo_fold";

    public static final String PROFILE_LEGACY = "legacy";
    public static final String PROFILE_SAFE = "safe";
    public static final String PROFILE_BALANCED = "balanced";
    public static final String PROFILE_CUSTOM = "custom";

    public static final List<String> FEATURES = Collections.unmodifiableList(Arrays.asList(
            FEATURE_DEEP_SCAN,
            FEATURE_KNOWN_WEAK_KEPT,
            FEATURE_VERB_GUARD,
            FEATURE_RU_YO_FOLD));

    public static final List<String> PROFILES = Collections.unmodifiableList(Arrays.asList(
            PROFILE_LEGACY,
            PROFILE_SAFE,
            PROFILE_BALANCED));

    private AutocorrectFeatureSettings() {
    }

    public static boolean isFeature(String id) {
        return id != null && FEATURES.contains(id);
    }

    public static boolean isProfile(String id) {
        return id != null && PROFILES.contains(id);
    }

    public static boolean defaultEnabled(String id) {
        return isFeature(id);
    }
}
