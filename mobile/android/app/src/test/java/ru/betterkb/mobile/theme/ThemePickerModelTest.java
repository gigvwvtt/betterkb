package ru.betterkb.mobile.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import ru.betterkb.mobile.engine.Engine;

public class ThemePickerModelTest {
    private static Engine.Theme theme(String key, String name, boolean dark) {
        Engine.Theme theme = new Engine.Theme();
        theme.key = key;
        theme.name = name;
        theme.dark = dark;
        return theme;
    }

    @Test
    public void choicesFiltersSystemDedupesAndAppendsLocalizedSystemLast() {
        Engine.Theme fresh = theme("fresh", "Fresh", false);
        Engine.Theme system = theme("system", "System", false);
        Engine.Theme graphite = theme("graphite", "Graphite", true);
        Engine.Theme duplicate = theme("FRESH", "Fresh duplicate", false);
        List<Engine.Theme> input = Arrays.asList(null, fresh, system,
                theme("", "blank", false), graphite, duplicate);

        List<Engine.Theme> choices = ThemePickerModel.choices(input, "Системная");

        assertEquals(3, choices.size());
        assertSame(fresh, choices.get(0));
        assertSame(graphite, choices.get(1));
        assertEquals(ThemeResolver.SYSTEM_KEY, choices.get(2).key);
        assertEquals("Системная", choices.get(2).name);
        assertTrue(ThemePickerModel.choices(null, "").size() == 1);
        assertEquals("System", ThemePickerModel.choices(Collections.emptyList(), "  ").get(0).name);
    }

    @Test
    public void selectionPrefersStoredPreferenceThenFallsBackToEngineKey() {
        assertEquals("system", ThemePickerModel.selectedKey(" Системная ", "graphite"));
        assertEquals("graphite", ThemePickerModel.selectedKey("", "graphite"));
        assertEquals("fresh", ThemePickerModel.selectedKey(null, "fresh"));

        assertTrue(ThemePickerModel.isSelected("system", "fresh", "SYSTEM"));
        assertFalse(ThemePickerModel.isSelected("system", "fresh", "fresh"));
        assertTrue(ThemePickerModel.isSelected("", "fresh", "FRESH"));
        assertTrue(ThemePickerModel.isSelected("graphite", "fresh", "graphite"));
        assertFalse(ThemePickerModel.isSelected("", "", "graphite"));
    }

    @Test
    public void applyResolutionMatchesSystemNightAndStoredPreferenceRules() {
        assertEquals("fresh", ThemePickerModel.resolvedKey("system", false));
        assertEquals("graphite", ThemePickerModel.resolvedKey("system", true));
        assertEquals("amoled", ThemePickerModel.resolvedKey("amoled", true));

        assertEquals("system", ThemePickerModel.storedAfterApply("system", "fresh"));
        assertEquals("system", ThemePickerModel.storedAfterApply("system", "graphite"));
        assertEquals("graphite", ThemePickerModel.storedAfterApply("graphite", "graphite"));
    }

    @Test
    public void systemPreviewFollowsNightModeAndConcreteChoiceUsesItsOwnPalette() {
        Engine.Theme fresh = theme("fresh", "Fresh", false);
        Engine.Theme graphite = theme("graphite", "Graphite", true);
        Engine.Theme amoled = theme("amoled", "AMOLED", true);
        List<Engine.Theme> themes = new ArrayList<>(Arrays.asList(fresh, graphite, amoled));
        Engine.Theme system = theme("system", "System", false);

        assertSame(fresh, ThemePickerModel.previewFor(system, themes, "graphite", false));
        assertSame(graphite, ThemePickerModel.previewFor(system, themes, "fresh", true));
        assertSame(amoled, ThemePickerModel.previewFor(amoled, themes, "fresh", true));
        assertSame(system, ThemePickerModel.previewFor(system, null, "fresh", false));
    }

    @Test
    public void systemPreviewFallsBackToCurrentEngineThemeWhenResolvedThemeMissing() {
        Engine.Theme graphite = theme("graphite", "Graphite", true);
        Engine.Theme system = theme("system", "System", false);

        assertSame(graphite, ThemePickerModel.previewFor(system,
                Collections.singletonList(graphite), "graphite", false));
    }
}
