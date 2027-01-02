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
        assertEquals("line one", ClipboardPanelState.cardTitle(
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

    @Test
    public void swipeHintReservesFooterBelowTheScrollList() {
        float density = 2.75f;
        float bottom = 400f;
        assertTrue(ClipboardPanelState.showsSwipeHint(true, 2));
        assertTrue(ClipboardPanelState.showsSwipeHint(true, 5));
        assertFalse(ClipboardPanelState.showsSwipeHint(true, 1));
        assertFalse(ClipboardPanelState.showsSwipeHint(true, 0));
        assertFalse(ClipboardPanelState.showsSwipeHint(false, 3));
        float hintFooter = ClipboardPanelState.footerHeightPx(true, density);
        float noFooter = ClipboardPanelState.footerHeightPx(false, density);
        assertEquals(ClipboardPanelState.SWIPE_HINT_HEIGHT_DP * density, hintFooter, 0.001f);
        assertEquals(0f, noFooter, 0.001f);
        float shownListBottom = ClipboardPanelState.listBottom(bottom, true, density);
        assertEquals(bottom - hintFooter, shownListBottom, 0.001f);
        assertEquals(bottom, ClipboardPanelState.listBottom(bottom, false, density), 0.001f);
        float hintCy = ClipboardPanelState.hintCenterY(bottom, true, density);
        assertTrue(hintCy > shownListBottom);
        assertTrue(hintCy < bottom);
        assertEquals(shownListBottom + hintFooter / 2f, hintCy, 0.001f);
    }

    @Test
    public void cardTextKeepsClearGapBeforePinAndEllipsizes() {
        float density = 2.75f;
        float pinLeft = 300f;
        assertEquals(pinLeft - ClipboardPanelState.CARD_TEXT_PIN_GAP_DP * density,
                ClipboardPanelState.cardTextRight(pinLeft, density), 0.001f);
        assertTrue(ClipboardPanelState.cardTextRight(pinLeft, density) < pinLeft);

        ClipboardPanelState.WidthMeasure measure = text -> text.length() * 10f;
        assertEquals("short", ClipboardPanelState.ellipsize("short", 100f, 10f, measure));
        assertEquals("", ClipboardPanelState.ellipsize(null, 100f, 10f, measure));
        assertEquals("", ClipboardPanelState.ellipsize("text", 0f, 10f, measure));
        assertEquals("", ClipboardPanelState.ellipsize("text", 5f, 10f, measure));
        assertEquals("abc\u2026", ClipboardPanelState.ellipsize("abcdefgh", 40f, 10f, measure));
        assertEquals("abcd\u2026", ClipboardPanelState.ellipsize("abcdefgh", 50f, 10f, measure));
        assertEquals("\u2026", ClipboardPanelState.ellipsize("abcdefgh", 15f, 10f, measure));
        String longText = "a".repeat(2000);
        String fitted = ClipboardPanelState.ellipsize(longText, 120f, 10f, measure);
        assertEquals("aaaaaaaaaaa\u2026", fitted);
        assertTrue(measure.width(fitted) <= 120f);
        assertEquals("abcdefgh", ClipboardPanelState.ellipsize("abcdefgh", 80f, 10f, measure));
    }
}
