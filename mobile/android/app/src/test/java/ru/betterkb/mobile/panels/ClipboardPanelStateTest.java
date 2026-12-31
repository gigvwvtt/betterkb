package ru.betterkb.mobile.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

import java.util.Arrays;
import java.util.Collections;

public class ClipboardPanelStateTest {
    @Test
    public void touchKindPrioritizesHeaderActionsAndGatesPin() {
        assertEquals(ClipboardPanelState.NONE, ClipboardPanelState.touchKind(
                false, true, true, true, true, true));
        assertEquals(ClipboardPanelState.PASTE, ClipboardPanelState.touchKind(
                true, true, true, true, true, true));
        assertEquals(ClipboardPanelState.CLEAR, ClipboardPanelState.touchKind(
                true, true, false, true, true, true));
        assertEquals(ClipboardPanelState.CARD, ClipboardPanelState.touchKind(
                true, false, false, false, true, true));
        assertEquals(ClipboardPanelState.PIN, ClipboardPanelState.touchKind(
                true, true, false, false, true, true));
        assertEquals(ClipboardPanelState.CARD, ClipboardPanelState.touchKind(
                true, false, false, false, true, true));
        assertEquals(ClipboardPanelState.CARD, ClipboardPanelState.touchKind(
                true, true, false, false, true, false));
        assertEquals(ClipboardPanelState.NONE, ClipboardPanelState.touchKind(
                true, true, false, false, false, true));
    }

    @Test
    public void cardTitleNormalizesNewlinesAndShowsPinnedMarkerOnlyWhenPro() {
        assertEquals("line one line two", ClipboardPanelState.cardTitle(
                "line one\nline two", true, false, "PIN"));
        assertEquals("PIN line one line two", ClipboardPanelState.cardTitle(
                "line one\nline two", true, true, "PIN"));
        assertEquals("PIN line one", ClipboardPanelState.cardTitle(
                "line one", true, true, ""));
        assertEquals("line one", ClipboardPanelState.cardTitle(
                "line one", false, true, "PIN"));
        assertEquals("", ClipboardPanelState.cardTitle(null, true, true, "PIN"));
    }

    @Test
    public void pinnedCountTracksProEntriesAndClearPolicy() {
        Engine.ClipboardEntry pinned = new Engine.ClipboardEntry("pin", 2, true);
        Engine.ClipboardEntry plain = new Engine.ClipboardEntry("plain", 1, false);
        assertEquals(1, ClipboardPanelState.pinnedCount(true, Arrays.asList(plain, pinned)));
        assertEquals(0, ClipboardPanelState.pinnedCount(false, Arrays.asList(plain, pinned)));
        assertEquals(0, ClipboardPanelState.pinnedCount(true, Collections.emptyList()));
        assertEquals(0, ClipboardPanelState.pinnedCount(true, null));
        assertTrue(ClipboardPanelState.clearKeepsPinned(true));
        assertFalse(ClipboardPanelState.clearKeepsPinned(false));
        assertTrue(ClipboardPanelState.showsPin(true));
        assertFalse(ClipboardPanelState.showsPin(false));
    }
}
