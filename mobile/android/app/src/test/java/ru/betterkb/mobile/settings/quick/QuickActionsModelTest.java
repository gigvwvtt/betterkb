package ru.betterkb.mobile.settings.quick;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class QuickActionsModelTest {
    private static final String[] ALL = {"clipboard", "editor", "launcher", "themes", "settings"};

    @Test
    public void savedOrderIsKeptAndUnknownValuesAreIgnored() {
        List<String> active = QuickActionsModel.active(
                Arrays.asList("themes", "clipboard", "nope", "themes"), ALL);
        assertEquals(Arrays.asList("themes", "clipboard"), active);
    }

    @Test
    public void hiddenIsEverythingNotActiveInCanonicalOrder() {
        List<String> hidden = QuickActionsModel.hidden(
                Arrays.asList("themes", "clipboard"), ALL);
        assertEquals(Arrays.asList("editor", "launcher", "settings"), hidden);
    }

    @Test
    public void hideAndRestoreRoundTrip() {
        List<String> active = new ArrayList<>(Arrays.asList("clipboard", "editor"));
        List<String> hidden = QuickActionsModel.hide(active, "clipboard");
        assertEquals(Collections.singletonList("editor"), hidden);
        List<String> restored = QuickActionsModel.restore(hidden, "clipboard", ALL);
        assertEquals(Arrays.asList("editor", "clipboard"), restored);
        assertEquals(Arrays.asList("editor", "clipboard"),
                QuickActionsModel.restore(restored, "clipboard", ALL));
    }

    @Test
    public void moveReordersWithinBounds() {
        List<String> active = new ArrayList<>(Arrays.asList("a", "b", "c"));
        assertEquals(Arrays.asList("b", "a", "c"), QuickActionsModel.move(active, 1, 0));
        assertEquals(Arrays.asList("a", "c", "b"), QuickActionsModel.move(active, 2, 1));
        assertEquals(Arrays.asList("a", "b", "c"), QuickActionsModel.move(active, 0, 99));
        assertEquals(active, QuickActionsModel.move(active, -1, 0));
    }

    @Test
    public void destinationForGapMatchesUpwardAndDownwardDrags() {
        assertEquals(1, QuickActionsModel.destinationForGap(0, 2, 5));
        assertEquals(4, QuickActionsModel.destinationForGap(0, 5, 5));
        assertEquals(0, QuickActionsModel.destinationForGap(3, 0, 5));
        assertEquals(2, QuickActionsModel.destinationForGap(2, 3, 5));
        assertEquals(0, QuickActionsModel.destinationForGap(0, 0, 0));
        assertEquals(4, QuickActionsModel.destinationForGap(4, 99, 5));
    }

    @Test
    public void snippetsStartsHiddenUntilRestored() {
        String[] all = {"clipboard", "editor", "launcher", "themes", "settings", "snippets"};
        List<String> initial = new ArrayList<>(
                Arrays.asList("clipboard", "editor", "launcher", "themes", "settings"));
        List<String> active = QuickActionsModel.active(initial, all);
        assertEquals(Collections.singletonList("snippets"),
                QuickActionsModel.hidden(active, all));
        List<String> restored = QuickActionsModel.restore(active, "snippets", all);
        assertEquals(Arrays.asList("clipboard", "editor", "launcher", "themes", "settings",
                "snippets"), restored);
        assertTrue(QuickActionsModel.hidden(restored, all).isEmpty());
    }
}
