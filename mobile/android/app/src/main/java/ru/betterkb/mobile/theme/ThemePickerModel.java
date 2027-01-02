package ru.betterkb.mobile.theme;

import ru.betterkb.mobile.engine.Engine;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Pure theme-picker ordering, selection and preview helpers for the in-keyboard picker. */
public final class ThemePickerModel {
    private ThemePickerModel() {
    }

    /**
     * Returns every valid non-System theme in catalog order, deduped, with one
     * localized System entry appended at the end.
     */
    public static List<Engine.Theme> choices(List<Engine.Theme> engineThemes, String systemLabel) {
        List<Engine.Theme> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (engineThemes != null) {
            for (Engine.Theme theme : engineThemes) {
                if (theme == null) continue;
                String key = theme.key == null ? "" : theme.key.trim();
                if (key.isEmpty() || ThemeResolver.isSystem(key)) continue;
                String normalized = key.toLowerCase(Locale.ROOT);
                if (!seen.add(normalized)) continue;
                out.add(theme);
            }
        }
        Engine.Theme system = new Engine.Theme();
        system.key = ThemeResolver.SYSTEM_KEY;
        system.name = systemLabel == null || systemLabel.trim().isEmpty()
                ? "System" : systemLabel.trim();
        out.add(system);
        return out;
    }

    /** Stored preference normalized like ThemeState.selectedKey with engine fallback. */
    public static String selectedKey(String storedPref, String engineThemeKey) {
        String stored = storedPref == null ? "" : storedPref.trim();
        if (!stored.isEmpty()) return ThemeResolver.isSystem(stored) ? ThemeResolver.SYSTEM_KEY : stored;
        return engineThemeKey == null ? "" : engineThemeKey.trim();
    }

    public static boolean isSelected(String storedPref, String engineThemeKey, String choiceKey) {
        String selected = selectedKey(storedPref, engineThemeKey);
        if (selected.isEmpty() || choiceKey == null) return false;
        if (ThemeResolver.isSystem(choiceKey)) return ThemeResolver.isSystem(selected);
        return selected.equalsIgnoreCase(choiceKey.trim());
    }

    /** Resolves a picker choice exactly like the keyboard/settings theme flow. */
    public static String resolvedKey(String choiceKey, boolean nightMode) {
        return ThemeResolver.resolveRequestedKey(choiceKey, nightMode);
    }

    public static String storedAfterApply(String choiceKey, String resolvedKey) {
        return ThemeResolver.storedPreference(choiceKey, resolvedKey);
    }

    /** Swatch source for a card; System uses the light/dark default palette. */
    public static Engine.Theme previewFor(Engine.Theme choice, List<Engine.Theme> engineThemes,
            String engineThemeKey, boolean nightMode) {
        if (choice == null) return null;
        if (!ThemeResolver.isSystem(choice.key)) return choice;
        String resolved = ThemeResolver.resolveSystemKey(nightMode);
        Engine.Theme fallback = null;
        if (engineThemes != null) {
            for (Engine.Theme theme : engineThemes) {
                if (theme == null || theme.key == null) continue;
                if (theme.key.equalsIgnoreCase(resolved)) return theme;
                if (fallback == null && engineThemeKey != null
                        && theme.key.equalsIgnoreCase(engineThemeKey)) {
                    fallback = theme;
                }
            }
        }
        return fallback == null ? choice : fallback;
    }
}
