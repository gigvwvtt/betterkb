package ru.betterkb.mobile.settings.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ru.betterkb.mobile.settings.core.PrefsGateway;

public class HomeOnboardingPrefsTest {
    private static final class FakePrefs implements PrefsGateway {
        final Map<String, Object> values = new LinkedHashMap<>();
        final List<String> writes = new ArrayList<>();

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
            Map<String, Object> pending = new LinkedHashMap<>();
            return new Editor() {
                @Override
                public Editor putBoolean(String key, boolean value) {
                    pending.put(key, value);
                    writes.add("boolean:" + key);
                    return this;
                }

                @Override
                public Editor putInt(String key, int value) {
                    pending.put(key, value);
                    writes.add("int:" + key);
                    return this;
                }

                @Override
                public Editor putString(String key, String value) {
                    pending.put(key, value);
                    writes.add("string:" + key);
                    return this;
                }

                @Override
                public void apply() {
                    values.putAll(pending);
                }

                @Override
                public boolean commit() {
                    values.putAll(pending);
                    return true;
                }
            };
        }
    }

    @Test
    public void defaultsFalseAndRoundTripsBooleanFlag() {
        FakePrefs prefs = new FakePrefs();
        assertFalse(HomeOnboardingPrefs.isTestTyped(prefs));
        HomeOnboardingPrefs.markTestTyped(prefs);
        assertTrue(HomeOnboardingPrefs.isTestTyped(prefs));
        HomeOnboardingPrefs.clearTestTyped(prefs);
        assertFalse(HomeOnboardingPrefs.isTestTyped(prefs));
    }

    @Test
    public void markAndClearWriteOnlyTheBooleanCompletionKey() {
        FakePrefs prefs = new FakePrefs();
        HomeOnboardingPrefs.markTestTyped(prefs);
        HomeOnboardingPrefs.clearTestTyped(prefs);
        assertEquals(2, prefs.writes.size());
        assertEquals("boolean:" + HomeOnboardingPrefs.KEY_TEST_TYPED, prefs.writes.get(0));
        assertEquals("boolean:" + HomeOnboardingPrefs.KEY_TEST_TYPED, prefs.writes.get(1));
        assertEquals(Boolean.FALSE, prefs.values.get(HomeOnboardingPrefs.KEY_TEST_TYPED));
        assertNull(prefs.values.get("home_test_text"));
    }

    @Test
    public void nullGatewayIsSafe() {
        assertFalse(HomeOnboardingPrefs.isTestTyped(null));
        HomeOnboardingPrefs.markTestTyped(null);
        HomeOnboardingPrefs.clearTestTyped(null);
    }
}
