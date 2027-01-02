package ru.betterkb.mobile.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import ru.betterkb.mobile.settings.core.PrefsGateway;
import ru.betterkb.mobile.ui.StripTransition;

public class StripMotionSettingsTest {
    private static final class FakePrefs implements PrefsGateway {
        final Map<String, Object> values = new HashMap<>();

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object value = values.get(key);
            return value instanceof Boolean ? (Boolean) value : defValue;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object value = values.get(key);
            return value instanceof Integer ? (Integer) value : defValue;
        }

        @Override
        public String getString(String key, String defValue) {
            Object value = values.get(key);
            return value instanceof String ? (String) value : defValue;
        }

        @Override
        public Editor edit() {
            return new Editor() {
                @Override
                public Editor putBoolean(String key, boolean value) {
                    values.put(key, value);
                    return this;
                }

                @Override
                public Editor putInt(String key, int value) {
                    values.put(key, value);
                    return this;
                }

                @Override
                public Editor putString(String key, String value) {
                    values.put(key, value);
                    return this;
                }

                @Override
                public void apply() {}

                @Override
                public boolean commit() {
                    return true;
                }
            };
        }
    }

    @Test
    public void defaultsAndBoundsMatchTunedStripTransition() {
        assertEquals(StripMotionSettings.DEFAULT_DURATION_MS, StripTransition.DURATION_MS);
        assertEquals(StripMotionSettings.DEFAULT_SLIDE_DP, (int) StripTransition.SLIDE_DP);
        assertEquals(StripMotionSettings.DEFAULT_EASE_PERCENT, StripTransition.EASE_PERCENT);
        assertEquals(200, StripMotionSettings.DEFAULT_DURATION_MS);
        assertEquals(6, StripMotionSettings.DEFAULT_SLIDE_DP);
        assertEquals(65, StripMotionSettings.DEFAULT_EASE_PERCENT);
        assertEquals(60, StripMotionSettings.MIN_DURATION_MS);
        assertEquals(400, StripMotionSettings.MAX_DURATION_MS);
        assertEquals(0, StripMotionSettings.MIN_SLIDE_DP);
        assertEquals(12, StripMotionSettings.MAX_SLIDE_DP);
        assertEquals(0, StripMotionSettings.MIN_EASE_PERCENT);
        assertEquals(100, StripMotionSettings.MAX_EASE_PERCENT);
        assertEquals(StripMotionSettings.defaults(),
                new StripMotionSettings.Values(200, 6, 65));
    }

    @Test
    public void clampsEverySliderIntoSupportedBounds() {
        assertEquals(StripMotionSettings.MIN_DURATION_MS,
                StripMotionSettings.clampDuration(-10));
        assertEquals(StripMotionSettings.MIN_DURATION_MS,
                StripMotionSettings.clampDuration(59));
        assertEquals(60, StripMotionSettings.clampDuration(60));
        assertEquals(250, StripMotionSettings.clampDuration(250));
        assertEquals(StripMotionSettings.MAX_DURATION_MS,
                StripMotionSettings.clampDuration(401));
        assertEquals(StripMotionSettings.MAX_DURATION_MS,
                StripMotionSettings.clampDuration(5000));

        assertEquals(StripMotionSettings.MIN_SLIDE_DP, StripMotionSettings.clampSlide(-3));
        assertEquals(7, StripMotionSettings.clampSlide(7));
        assertEquals(StripMotionSettings.MAX_SLIDE_DP, StripMotionSettings.clampSlide(13));

        assertEquals(StripMotionSettings.MIN_EASE_PERCENT, StripMotionSettings.clampEase(-1));
        assertEquals(45, StripMotionSettings.clampEase(45));
        assertEquals(StripMotionSettings.MAX_EASE_PERCENT, StripMotionSettings.clampEase(101));
    }

    @Test
    public void normalizeReportsNormalizedValues() {
        StripMotionSettings.Values normalized = StripMotionSettings.normalize(5, -2, 250);
        assertEquals(StripMotionSettings.MIN_DURATION_MS, normalized.durationMs);
        assertEquals(StripMotionSettings.MIN_SLIDE_DP, normalized.slideDp);
        assertEquals(StripMotionSettings.MAX_EASE_PERCENT, normalized.easePercent);
        assertNotEquals(new StripMotionSettings.Values(5, -2, 250), normalized);
        assertEquals(new StripMotionSettings.Values(310, 9, 40),
                StripMotionSettings.normalize(310, 9, 40));
    }

    @Test
    public void loadAndSavePersistNormalizedValuesInBetterkbUiPrefs() {
        FakePrefs prefs = new FakePrefs();
        assertEquals(StripMotionSettings.defaults(), StripMotionSettings.load(prefs));
        assertEquals(StripMotionSettings.defaults(), StripMotionSettings.load(null));

        StripMotionSettings.save(prefs, 310, 9, 40);
        assertEquals(310, prefs.values.get(StripMotionSettings.DURATION_KEY));
        assertEquals(9, prefs.values.get(StripMotionSettings.SLIDE_KEY));
        assertEquals(40, prefs.values.get(StripMotionSettings.EASE_KEY));
        assertEquals(new StripMotionSettings.Values(310, 9, 40),
                StripMotionSettings.load(prefs));
        assertEquals("betterkb_ui", StripMotionSettings.PREFS);
        assertTrue(StripMotionSettings.DURATION_KEY.contains("strip"));
        assertTrue(StripMotionSettings.SLIDE_KEY.contains("strip"));
        assertTrue(StripMotionSettings.EASE_KEY.contains("strip"));

        StripMotionSettings.save(prefs, 1, 99, -7);
        assertEquals(StripMotionSettings.MIN_DURATION_MS,
                prefs.values.get(StripMotionSettings.DURATION_KEY));
        assertEquals(StripMotionSettings.MAX_SLIDE_DP,
                prefs.values.get(StripMotionSettings.SLIDE_KEY));
        assertEquals(StripMotionSettings.MIN_EASE_PERCENT,
                prefs.values.get(StripMotionSettings.EASE_KEY));
    }

    @Test
    public void storedOutOfRangePrefsAreClampedOnLoad() {
        FakePrefs prefs = new FakePrefs();
        prefs.values.put(StripMotionSettings.DURATION_KEY, 10);
        prefs.values.put(StripMotionSettings.SLIDE_KEY, 11);
        prefs.values.put(StripMotionSettings.EASE_KEY, 70);
        assertEquals(new StripMotionSettings.Values(60, 11, 70),
                StripMotionSettings.load(prefs));
    }
}
