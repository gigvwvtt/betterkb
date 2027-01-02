package ru.betterkb.mobile.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class QuickActionsPrefsTest {
    @Test
    public void defaultOrderContainsAllActions() {
        List<String> all = QuickActionsPrefs.defaultOrder();
        assertEquals(Arrays.asList("clipboard", "editor", "launcher", "themes", "settings"), all);
        assertEquals(all, QuickActionsPrefs.parse(null));
    }

    @Test
    public void emptyStringDisablesAllActions() {
        assertTrue(QuickActionsPrefs.parse("").isEmpty());
        assertTrue(QuickActionsPrefs.parse("   ").isEmpty());
        assertEquals("", QuickActionsPrefs.serialize(Collections.emptyList()));
    }

    @Test
    public void parsePreservesConfiguredOrder() {
        assertEquals(Arrays.asList("settings", "clipboard", "editor"),
                QuickActionsPrefs.parse("settings,clipboard,editor"));
    }

    @Test
    public void parseDropsUnknownAndDuplicates() {
        assertEquals(Arrays.asList("themes", "launcher"),
                QuickActionsPrefs.parse("themes, unknown, launcher,themes,"));
        assertTrue(QuickActionsPrefs.parse("unknown,other").isEmpty());
    }

    @Test
    public void serializeRoundTripsParse() {
        List<String> actions = Arrays.asList("editor", "settings", "clipboard");
        String stored = QuickActionsPrefs.serialize(actions);
        assertEquals("editor,settings,clipboard", stored);
        assertEquals(actions, QuickActionsPrefs.parse(stored));
    }

    @Test
    public void snippetsIsKnownOptInAndKeepsOrderWhenEnabled() {
        assertTrue(QuickActionsPrefs.isKnown("snippets"));
        assertEquals(Arrays.asList("clipboard", "editor", "launcher", "themes", "settings",
                "snippets"), Arrays.asList(QuickActionsPrefs.ACTIONS));
        assertEquals(Arrays.asList("themes", "snippets", "clipboard"),
                QuickActionsPrefs.parse("themes,snippets,clipboard"));
        assertTrue(!QuickActionsPrefs.defaultOrder().contains("snippets"));
    }
}
