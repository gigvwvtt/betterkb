package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class VariantBQuickModelTest {
    private static final String[] ALL = {"clipboard", "editor", "launcher", "themes", "settings"};

    @Test
    public void savedOrderIsKeptAndUnknownValuesAreIgnored() {
        List<String> active = VariantBQuickModel.active(
                Arrays.asList("themes", "clipboard", "nope", "themes"), ALL);
        assertEquals(Arrays.asList("themes", "clipboard"), active);
    }

    @Test
    public void hiddenIsEverythingNotActiveInCanonicalOrder() {
        List<String> hidden = VariantBQuickModel.hidden(
                Arrays.asList("themes", "clipboard"), ALL);
        assertEquals(Arrays.asList("editor", "launcher", "settings"), hidden);
    }

    @Test
    public void hideAndRestoreRoundTrip() {
        List<String> active = new ArrayList<>(Arrays.asList("clipboard", "editor"));
        List<String> hidden = VariantBQuickModel.hide(active, "clipboard");
        assertEquals(Collections.singletonList("editor"), hidden);
        List<String> restored = VariantBQuickModel.restore(hidden, "clipboard", ALL);
        assertEquals(Arrays.asList("editor", "clipboard"), restored);
        assertEquals(Arrays.asList("editor", "clipboard"),
                VariantBQuickModel.restore(restored, "clipboard", ALL));
    }

    @Test
    public void moveReordersWithinBounds() {
        List<String> active = new ArrayList<>(Arrays.asList("a", "b", "c"));
        assertEquals(Arrays.asList("b", "a", "c"), VariantBQuickModel.move(active, 1, 0));
        assertEquals(Arrays.asList("a", "c", "b"), VariantBQuickModel.move(active, 2, 1));
        assertEquals(Arrays.asList("a", "b", "c"), VariantBQuickModel.move(active, 0, 99));
        assertEquals(active, VariantBQuickModel.move(active, -1, 0));
    }
}
