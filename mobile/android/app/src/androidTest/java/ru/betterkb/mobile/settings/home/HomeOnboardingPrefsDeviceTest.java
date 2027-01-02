package ru.betterkb.mobile.settings.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import ru.betterkb.mobile.settings.core.PrefsGateway;
import ru.betterkb.mobile.settings.core.SharedPrefsGateway;

@RunWith(AndroidJUnit4.class)
public class HomeOnboardingPrefsDeviceTest {
    @Test
    public void completionFlagRoundTripsThroughSharedPrefsGatewayAsBoolean() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences raw = context.getSharedPreferences(
                HomeOnboardingPrefs.PREFS, Context.MODE_PRIVATE);
        boolean hadValue = raw.contains(HomeOnboardingPrefs.KEY_TEST_TYPED);
        boolean previous = raw.getBoolean(HomeOnboardingPrefs.KEY_TEST_TYPED, false);
        try {
            PrefsGateway prefs = new SharedPrefsGateway(raw);
            HomeOnboardingPrefs.clearTestTyped(prefs);
            assertFalse(HomeOnboardingPrefs.isTestTyped(prefs));

            HomeOnboardingPrefs.markTestTyped(prefs);
            assertTrue(HomeOnboardingPrefs.isTestTyped(prefs));
            Object stored = raw.getAll().get(HomeOnboardingPrefs.KEY_TEST_TYPED);
            assertTrue("persisted completion must be a boolean",
                    stored instanceof Boolean);
            assertEquals(Boolean.TRUE, stored);

            HomeOnboardingPrefs.clearTestTyped(prefs);
            assertFalse(HomeOnboardingPrefs.isTestTyped(prefs));
        } finally {
            SharedPreferences.Editor editor = raw.edit();
            if (hadValue) editor.putBoolean(HomeOnboardingPrefs.KEY_TEST_TYPED, previous);
            else editor.remove(HomeOnboardingPrefs.KEY_TEST_TYPED);
            editor.commit();
        }
    }
}
