package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class VariantFinalQuickModelTest {
    private static final String[] ALL = {"clipboard", "editor", "launcher", "themes", "settings"};

    @Test
    public void savedOrderIsKeptAndUnknownValuesAreIgnored() {
        List<String> active = VariantFinalQuickModel.active(
                Arrays.asList("themes", "clipboard", "nope", "themes"), ALL);
        assertEquals(Arrays.asList("themes", "clipboard"), active);
    }

    @Test
    public void hiddenIsEverythingNotActiveInCanonicalOrder() {
        List<String> hidden = VariantFinalQuickModel.hidden(
                Arrays.asList("themes", "clipboard"), ALL);
        assertEquals(Arrays.asList("editor", "launcher", "settings"), hidden);
    }

    @Test
    public void hideAndRestoreRoundTrip() {
        List<String> active = new ArrayList<>(Arrays.asList("clipboard", "editor"));
        List<String> hidden = VariantFinalQuickModel.hide(active, "clipboard");
        assertEquals(Collections.singletonList("editor"), hidden);
        List<String> restored = VariantFinalQuickModel.restore(hidden, "clipboard", ALL);
        assertEquals(Arrays.asList("editor", "clipboard"), restored);
        assertEquals(Arrays.asList("editor", "clipboard"),
                VariantFinalQuickModel.restore(restored, "clipboard", ALL));
    }

    @Test
    public void moveReordersWithinBounds() {
        List<String> active = new ArrayList<>(Arrays.asList("a", "b", "c"));
        assertEquals(Arrays.asList("b", "a", "c"), VariantFinalQuickModel.move(active, 1, 0));
        assertEquals(Arrays.asList("a", "c", "b"), VariantFinalQuickModel.move(active, 2, 1));
        assertEquals(Arrays.asList("a", "b", "c"), VariantFinalQuickModel.move(active, 0, 99));
        assertEquals(active, VariantFinalQuickModel.move(active, -1, 0));
    }

    @Test
    public void destinationForGapMatchesUpwardAndDownwardDrags() {
        assertEquals(1, VariantFinalQuickModel.destinationForGap(0, 2, 5));
        assertEquals(4, VariantFinalQuickModel.destinationForGap(0, 5, 5));
        assertEquals(0, VariantFinalQuickModel.destinationForGap(3, 0, 5));
        assertEquals(2, VariantFinalQuickModel.destinationForGap(2, 3, 5));
        assertEquals(0, VariantFinalQuickModel.destinationForGap(0, 0, 0));
        assertEquals(4, VariantFinalQuickModel.destinationForGap(4, 99, 5));
    }
}
