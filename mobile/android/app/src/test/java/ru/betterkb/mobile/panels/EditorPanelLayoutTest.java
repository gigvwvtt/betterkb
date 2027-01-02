package ru.betterkb.mobile.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class EditorPanelLayoutTest {
    @Test
    public void actionCatalogAndGroupsKeepEditorActionSet() {
        Set<String> expected = new HashSet<>(Arrays.asList(
                "undo", "redo", "cut", "copy", "paste", "selectall",
                "left", "right", "wordleft", "wordright", "home", "end"));
        assertEquals(expected.size(), EditorPanelLayout.ACTION_COUNT);
        assertEquals(expected, new HashSet<>(Arrays.asList(EditorPanelLayout.ACTIONS)));
        assertEquals(2, EditorPanelLayout.GROUP_COUNT[0]);
        assertEquals(4, EditorPanelLayout.GROUP_COUNT[1]);
        assertEquals(6, EditorPanelLayout.GROUP_COUNT[2]);
        assertEquals(0, EditorPanelLayout.groupForAction(0));
        assertEquals(0, EditorPanelLayout.groupForAction(1));
        assertEquals(1, EditorPanelLayout.groupForAction(5));
        assertEquals(2, EditorPanelLayout.groupForAction(6));
        assertEquals(2, EditorPanelLayout.groupForAction(11));
    }

    @Test
    public void buttonsCloseHeaderAndRowsFitPanelBoundsAcrossHeights() {
        float density = 2.75f;
        float width = 360f * density;
        float closeWidth = 72f * density;
        float[] panels = {61f * density, 95f * density, 127f * density, 170f * density};
        for (float available : panels) {
            EditorPanelLayout layout = new EditorPanelLayout();
            float top = 4f * density;
            layout.compute(width, top, top + available, density, closeWidth);
            assertTrue(layout.headerHeight() > 0f);
            assertTrue(layout.headerBottom() <= top + available + 0.001f);
            assertTrue(layout.closeLeft() >= 0f);
            assertTrue(layout.closeRight() <= width + 0.001f);
            assertTrue(layout.closeBottom() <= layout.headerBottom() + 0.001f);
            assertTrue(layout.closeTop() >= layout.headerTop() - 0.001f);
            assertTrue(layout.closeContains(
                    layout.closeCenterX(), layout.closeCenterY()));
            for (int g = 0; g < EditorPanelLayout.GROUP_COUNT_TOTAL; g++) {
                assertTrue(layout.rowHeight(g) > 0f);
                assertTrue(layout.rowTop(g) >= layout.headerBottom() - 0.001f);
                assertTrue(layout.rowBottom(g) <= top + available + 0.001f);
                assertTrue(layout.iconCenterY(g) - layout.iconSize(g) / 2f
                        >= layout.rowTop(g) - 0.001f);
                assertTrue(layout.labelCenterY(g) + layout.labelLineHeight(g) / 2f
                        <= layout.rowBottom(g) + 0.001f);
                assertTrue(layout.iconCenterY(g) < layout.labelCenterY(g));
                assertTrue(layout.groupLabelSize(g) > 0f);
            }
            for (int i = 0; i < EditorPanelLayout.ACTION_COUNT; i++) {
                int g = EditorPanelLayout.groupForAction(i);
                assertTrue(layout.actionLeft(i) >= 0f);
                assertTrue(layout.actionRight(i) <= width + 0.001f);
                assertTrue(layout.actionRight(i) > layout.actionLeft(i));
                assertTrue(layout.actionTop(i) >= layout.rowTop(g) - 0.001f);
                assertTrue(layout.actionBottom(i) <= layout.rowBottom(g) + 0.001f);
                assertEquals(i, layout.actionAt(
                        layout.actionCenterX(i), layout.actionCenterY(i)));
            }
            assertEquals(-1, layout.actionAt(0f, top + available / 2f));
        }
    }

    @Test
    public void buttonsWithinRowDoNotOverlapAndHistorySpansWider() {
        float density = 2f;
        float width = 320f * density;
        EditorPanelLayout layout = new EditorPanelLayout();
        layout.compute(width, 0f, 140f * density, density, 64f * density);
        for (int g = 0; g < EditorPanelLayout.GROUP_COUNT_TOTAL; g++) {
            int start = EditorPanelLayout.GROUP_START[g];
            int count = EditorPanelLayout.GROUP_COUNT[g];
            for (int i = 0; i < count; i++) {
                int idx = start + i;
                if (i > 0) {
                    assertTrue(layout.actionLeft(idx) >= layout.actionRight(idx - 1) - 0.001f);
                }
            }
        }
        float historyWidth = layout.actionRight(0) - layout.actionLeft(0);
        float clipboardWidth = layout.actionRight(2) - layout.actionLeft(2);
        float cursorWidth = layout.actionRight(6) - layout.actionLeft(6);
        assertTrue(historyWidth > clipboardWidth);
        assertTrue(clipboardWidth > cursorWidth);
        assertTrue(cursorWidth > 30f * density);
        assertTrue(layout.rowHeight(0) > 20f * density);
        assertTrue(layout.closeLeft() >= layout.labelLeft() + layout.labelColumnWidth());
    }
}
