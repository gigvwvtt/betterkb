package ru.betterkb.mobile.settings.home;

import ru.betterkb.mobile.settings.core.PrefsGateway;

/**
 * Persistent completion marker for the home onboarding "Test typing" step.
 * Only the boolean flag is stored; typed text stays in instance state only.
 */
public final class HomeOnboardingPrefs {
    public static final String PREFS = "betterkb_ui";
    public static final String KEY_TEST_TYPED = "home_test_typed";

    private HomeOnboardingPrefs() {
    }

    public static boolean isTestTyped(PrefsGateway prefs) {
        return prefs != null && prefs.getBoolean(KEY_TEST_TYPED, false);
    }

    public static void markTestTyped(PrefsGateway prefs) {
        if (prefs == null) return;
        prefs.edit().putBoolean(KEY_TEST_TYPED, true).apply();
    }

    public static void clearTestTyped(PrefsGateway prefs) {
        if (prefs == null) return;
        prefs.edit().putBoolean(KEY_TEST_TYPED, false).apply();
    }
}
