package ru.betterkb.mobile.settings;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Locale;

/** Case-insensitive visibility filter for the settings preference tree. */
public final class SettingsFilter {
    private SettingsFilter() {}

    public static void apply(PreferenceScreen screen, String query) {
        if (screen == null) return;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            Preference pref = screen.getPreference(i);
            if (pref instanceof PreferenceCategory) {
                PreferenceCategory cat = (PreferenceCategory) pref;
                boolean categoryMatches = !q.isEmpty() && contains(cat.getTitle(), q);
                boolean any = false;
                for (int j = 0; j < cat.getPreferenceCount(); j++) {
                    Preference child = cat.getPreference(j);
                    boolean visible = q.isEmpty() || categoryMatches || matches(child, q);
                    child.setVisible(visible);
                    if (visible) any = true;
                }
                cat.setVisible(any);
            } else {
                pref.setVisible(q.isEmpty() || matches(pref, q));
            }
        }
    }

    public static boolean matches(Preference pref, String q) {
        return matches(pref.getTitle(), pref.getSummary(), pref.getKey(), q);
    }

    /** Pure label match shared by the preference-tree filter and unit tests. */
    public static boolean matches(CharSequence title, CharSequence summary,
                                  CharSequence key, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return contains(title, q)
                || contains(summary, q)
                || contains(key, q);
    }

    public static boolean contains(CharSequence text, String q) {
        return text != null && text.toString().toLowerCase(Locale.ROOT).contains(q);
    }
}
