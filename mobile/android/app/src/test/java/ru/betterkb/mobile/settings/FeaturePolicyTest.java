package ru.betterkb.mobile.settings;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class FeaturePolicyTest {
    @Test
    public void releaseAlwaysUsesSelectedWinnerAndIgnoresPersistedFlags() {
        Map<String, Boolean> settings = new HashMap<>();
        assertEquals(FeaturePolicy.EMOJI_SEARCH_ROW,
                FeaturePolicy.emojiSearchMode(settings, false));
        settings.put(FeaturePolicy.FLAG_EMOJI_SPLIT, true);
        assertEquals(FeaturePolicy.EMOJI_SEARCH_ROW,
                FeaturePolicy.emojiSearchMode(settings, false));
        settings.put(FeaturePolicy.FLAG_EMOJI_ROW, false);
        assertEquals(FeaturePolicy.EMOJI_SEARCH_ROW,
                FeaturePolicy.emojiSearchMode(settings, false));
    }

    @Test
    public void debugLetsDevelopersCompareEmojiSearchExperiments() {
        Map<String, Boolean> settings = new HashMap<>();
        assertEquals(FeaturePolicy.EMOJI_SEARCH_OFF,
                FeaturePolicy.emojiSearchMode(settings, true));
        settings.put(FeaturePolicy.FLAG_EMOJI_ROW, true);
        assertEquals(FeaturePolicy.EMOJI_SEARCH_ROW,
                FeaturePolicy.emojiSearchMode(settings, true));
        settings.put(FeaturePolicy.FLAG_EMOJI_SPLIT, true);
        assertEquals(FeaturePolicy.EMOJI_SEARCH_SPLIT,
                FeaturePolicy.emojiSearchMode(settings, true));
        settings.put(FeaturePolicy.FLAG_EMOJI_SPLIT, false);
        assertEquals(FeaturePolicy.EMOJI_SEARCH_ROW,
                FeaturePolicy.emojiSearchMode(settings, true));
        assertEquals(FeaturePolicy.EMOJI_SEARCH_OFF,
                FeaturePolicy.emojiSearchMode(null, true));
    }
}
