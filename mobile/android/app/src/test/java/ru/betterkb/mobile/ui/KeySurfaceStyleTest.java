package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.theme.ThemeRoles;

public class KeySurfaceStyleTest {
    private static final int[] KEY_KINDS = {1, 2, 3, 5, 6, 13, 14, 15, 17};

    private static boolean has(int flags, int flag) {
        return KeySurfaceStyle.has(flags, flag);
    }

    @Test
    public void transparentSuppressesCapsAndBordersForAllKeyKinds() {
        ThemeRoles.Metrics boxed = ThemeRoles.metrics(ThemeRoles.Family.GRADIENT, true);
        for (int kind : KEY_KINDS) {
            for (boolean pressed : new boolean[]{false, true}) {
                int flags = KeySurfaceStyle.resolve(kind, pressed, false, boxed, true);
                String label = "kind " + kind + " pressed=" + pressed;
                assertFalse(label + " no cap", has(flags, KeySurfaceStyle.DRAW_CAP));
                assertFalse(label + " no shadow", has(flags, KeySurfaceStyle.DRAW_SHADOW));
                assertFalse(label + " no outline", has(flags, KeySurfaceStyle.DRAW_OUTLINE));
                if (pressed) {
                    assertTrue(label + " pressed highlight",
                            has(flags, KeySurfaceStyle.PRESSED_HIGHLIGHT));
                    assertTrue(label + " pressed label",
                            has(flags, KeySurfaceStyle.PRESSED_LABEL));
                    assertFalse(label + " not on-surface while pressed",
                            has(flags, KeySurfaceStyle.ON_SURFACE_LABEL));
                } else {
                    assertTrue(label + " on-surface label",
                            has(flags, KeySurfaceStyle.ON_SURFACE_LABEL));
                    assertFalse(label + " no pressed highlight",
                            has(flags, KeySurfaceStyle.PRESSED_HIGHLIGHT));
                    assertFalse(label + " no pressed label",
                            has(flags, KeySurfaceStyle.PRESSED_LABEL));
                }
            }
        }
    }

    @Test
    public void transparentOverridesBoxedAndNativeOutlines() {
        for (ThemeRoles.Family family : ThemeRoles.Family.values()) {
            ThemeRoles.Metrics boxed = ThemeRoles.metrics(family, true);
            assertTrue(family + " boxed outline", boxed.outline);
            int transparent = KeySurfaceStyle.resolve(3, false, false, boxed, true);
            assertFalse(family + " transparent hides boxed outline",
                    has(transparent, KeySurfaceStyle.DRAW_OUTLINE));
            assertFalse(family + " transparent hides boxed cap",
                    has(transparent, KeySurfaceStyle.DRAW_CAP));

            int restored = KeySurfaceStyle.resolve(3, false, false, boxed, false);
            assertTrue(family + " boxed cap restored",
                    has(restored, KeySurfaceStyle.DRAW_CAP));
            assertTrue(family + " boxed outline restored",
                    has(restored, KeySurfaceStyle.DRAW_OUTLINE));
        }
        for (ThemeRoles.Family family : new ThemeRoles.Family[]{
                ThemeRoles.Family.OUTLINE, ThemeRoles.Family.ZE_CLASSIC}) {
            ThemeRoles.Metrics nativeOutline = ThemeRoles.metrics(family, false);
            int flags = KeySurfaceStyle.resolve(3, false, false, nativeOutline, false);
            assertTrue(family + " native outline", has(flags, KeySurfaceStyle.DRAW_OUTLINE));
            int hidden = KeySurfaceStyle.resolve(3, false, false, nativeOutline, true);
            assertFalse(family + " transparent wins over native outline",
                    has(hidden, KeySurfaceStyle.DRAW_OUTLINE));
        }
    }

    @Test
    public void falsePreservesCurrentCapBehavior() {
        ThemeRoles.Metrics gradient = ThemeRoles.metrics(ThemeRoles.Family.GRADIENT, false);
        int letter = KeySurfaceStyle.resolve(1, false, false, gradient, false);
        assertFalse(has(letter, KeySurfaceStyle.DRAW_CAP));
        assertTrue(has(letter, KeySurfaceStyle.ON_SURFACE_LABEL));

        int letterPressed = KeySurfaceStyle.resolve(1, true, false, gradient, false);
        assertTrue(has(letterPressed, KeySurfaceStyle.DRAW_CAP));
        assertTrue(has(letterPressed, KeySurfaceStyle.DRAW_SHADOW));
        assertFalse(has(letterPressed, KeySurfaceStyle.DRAW_OUTLINE));
        assertTrue(has(letterPressed, KeySurfaceStyle.PRESSED_LABEL));
        assertFalse(has(letterPressed, KeySurfaceStyle.ON_SURFACE_LABEL));

        int button = KeySurfaceStyle.resolve(6, false, false, gradient, false);
        assertTrue(has(button, KeySurfaceStyle.DRAW_CAP));
        assertTrue(has(button, KeySurfaceStyle.DRAW_SHADOW));
        assertFalse(has(button, KeySurfaceStyle.DRAW_OUTLINE));

        ThemeRoles.Metrics outline = ThemeRoles.metrics(ThemeRoles.Family.OUTLINE, false);
        int enter = KeySurfaceStyle.resolve(3, false, false, outline, false);
        assertTrue(has(enter, KeySurfaceStyle.DRAW_CAP));
        assertFalse(has(enter, KeySurfaceStyle.DRAW_SHADOW));
        assertTrue(has(enter, KeySurfaceStyle.DRAW_OUTLINE));

        int spaceNoShape = KeySurfaceStyle.resolve(5, false, true, gradient, false);
        assertFalse(has(spaceNoShape, KeySurfaceStyle.DRAW_CAP));
        assertTrue(has(spaceNoShape, KeySurfaceStyle.ON_SURFACE_LABEL));
        int spaceNoShapePressed = KeySurfaceStyle.resolve(5, true, true, gradient, false);
        assertTrue(has(spaceNoShapePressed, KeySurfaceStyle.DRAW_CAP));
        int spaceShaped = KeySurfaceStyle.resolve(5, false, false, gradient, false);
        assertTrue(has(spaceShaped, KeySurfaceStyle.DRAW_CAP));

        ThemeRoles.Metrics flat = ThemeRoles.metrics(ThemeRoles.Family.FLAT, false);
        int flatButton = KeySurfaceStyle.resolve(6, false, false, flat, false);
        assertFalse(has(flatButton, KeySurfaceStyle.DRAW_CAP));
        assertTrue(has(flatButton, KeySurfaceStyle.ON_SURFACE_LABEL));
        int flatPressed = KeySurfaceStyle.resolve(6, true, false, flat, false);
        assertTrue(has(flatPressed, KeySurfaceStyle.DRAW_CAP));
        assertFalse(has(flatPressed, KeySurfaceStyle.DRAW_SHADOW));
        assertFalse(has(flatPressed, KeySurfaceStyle.DRAW_OUTLINE));
    }

    @Test
    public void transparentPressedStillDrawsHighlightAndPressedLabel() {
        ThemeRoles.Metrics boxed = ThemeRoles.metrics(ThemeRoles.Family.BOXED, true);
        int flags = KeySurfaceStyle.resolve(1, true, false, boxed, true);
        assertTrue(has(flags, KeySurfaceStyle.PRESSED_HIGHLIGHT));
        assertTrue(has(flags, KeySurfaceStyle.PRESSED_LABEL));
        assertFalse(has(flags, KeySurfaceStyle.DRAW_CAP));
        assertFalse(has(flags, KeySurfaceStyle.DRAW_SHADOW));
        assertFalse(has(flags, KeySurfaceStyle.DRAW_OUTLINE));
    }

    @Test
    public void transparentPrefKeyIsStable() {
        assertEquals("transparent_keys", KeySurfaceStyle.PREFS_KEY);
    }
}
