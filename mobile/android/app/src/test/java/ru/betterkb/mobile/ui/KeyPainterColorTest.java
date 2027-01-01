package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import ru.betterkb.mobile.engine.Engine;

public class KeyPainterColorTest {
    @Test
    public void actionKeysPreferActionForeground() {
        Engine.Theme theme = new Engine.Theme();
        theme.keyFg = 0xFF112233;
        theme.buttonFg = 0xFF445566;
        theme.actionFg = 0xFFABCDEF;
        theme.spaceFg = 0xFF778899;
        assertEquals(theme.actionFg, KeyPainter.preferredKeyColor(3, false, theme));
        assertEquals(theme.actionFg, KeyPainter.preferredKeyColor(2, true, theme));
        assertEquals(theme.buttonFg, KeyPainter.preferredKeyColor(2, false, theme));
        assertEquals(theme.keyFg, KeyPainter.preferredKeyColor(1, false, theme));
        assertEquals(theme.spaceFg, KeyPainter.preferredKeyColor(5, false, theme));
    }
}
