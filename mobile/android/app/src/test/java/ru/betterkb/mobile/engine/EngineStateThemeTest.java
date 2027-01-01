package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.lang.reflect.Field;

public class EngineStateThemeTest {
    private static void skipLayoutLoad(EngineState state) throws Exception {
        Field lang = EngineState.class.getDeclaredField("layoutLang");
        lang.setAccessible(true);
        lang.set(state, state.lang);
        Field mode = EngineState.class.getDeclaredField("layoutMode");
        mode.setAccessible(true);
        mode.set(state, state.mode);
        Field phonetic = EngineState.class.getDeclaredField("layoutPhonetic");
        phonetic.setAccessible(true);
        phonetic.set(state, state.phonetic);
    }

    private static String freshJson() {
        return "{\"theme\":{"
                + "\"key\":\"fresh\",\"name\":\"Fresh\",\"dark\":false,"
                + "\"bg1\":\"#fff8fafc\",\"bg2\":\"#fff8fafc\",\"bg3\":\"#fff8fafc\","
                + "\"key_bg\":\"#ffe3efef\",\"key_fg\":\"#ff1f2937\","
                + "\"button_bg\":\"#ffd7e9e8\",\"button_fg\":\"#ff1f2937\","
                + "\"action_bg\":\"#ff0f766e\",\"action_fg\":\"#ffffffff\","
                + "\"space_bg\":\"#ffd7e9e8\",\"space_fg\":\"#ff1f2937\","
                + "\"suggestion_fg\":\"#ff4b5563\",\"selected_fg\":\"#ff0f766e\","
                + "\"swipe\":\"#ff14b8a6\",\"hover_bg\":\"#ffd7e9e8\",\"hover_fg\":\"#ff1f2937\","
                + "\"style\":\"solid\",\"extra\":\"\",\"color\":\"light\","
                + "\"background_image\":\"\",\"preview\":\"\","
                + "\"prefers_no_space_shape\":false,\"companion\":\"\","
                + "\"companion_is_dark\":false}}";
    }

    private static String mochaJson() {
        return "{\"theme\":{"
                + "\"key\":\"catppuccin_mocha\",\"name\":\"Catppuccin Mocha\",\"dark\":true,"
                + "\"bg1\":\"#ff1e1e2e\",\"bg2\":\"#ff1e1e2e\",\"bg3\":\"#ff1e1e2e\","
                + "\"key_bg\":\"#ff313244\",\"key_fg\":\"#ffcdd6f4\","
                + "\"button_bg\":\"#ff45475a\",\"button_fg\":\"#ffcdd6f4\","
                + "\"action_bg\":\"#ff89b4fa\",\"action_fg\":\"#ff1e1e2e\","
                + "\"space_bg\":\"#ff45475a\",\"space_fg\":\"#ffcdd6f4\","
                + "\"suggestion_fg\":\"#ffa6adc8\",\"selected_fg\":\"#ff89b4fa\","
                + "\"swipe\":\"#ffcba6f7\",\"hover_bg\":\"#ff45475a\",\"hover_fg\":\"#ffcdd6f4\","
                + "\"style\":\"solid\",\"extra\":\"\",\"color\":\"dark\","
                + "\"background_image\":\"\",\"preview\":\"\","
                + "\"prefers_no_space_shape\":false,\"companion\":\"\","
                + "\"companion_is_dark\":false}}";
    }

    @Test
    public void placeholderThemeSentinelCannotMasqueradeAsFresh() {
        Engine.Theme theme = new Engine.Theme();
        assertEquals("", theme.key);
        assertFalse(theme.dark);
        assertEquals(0xFFF8FAFC, theme.bg1);
        assertEquals(0xFF0F766E, theme.actionBg);
        assertEquals("solid", theme.style);
    }

    @Test
    public void freshSnapshotParsesOnColdEngineState() throws Exception {
        EngineState state = new EngineState();
        skipLayoutLoad(state);
        state.applyFull(freshJson(), null);
        assertTrue(state.themeParsed);
        assertEquals("fresh", state.theme.key);
        assertFalse(state.theme.dark);
        assertEquals(0xFFF8FAFC, state.theme.bg1);
        assertEquals(0xFFF8FAFC, state.theme.bg2);
        assertEquals(0xFFF8FAFC, state.theme.bg3);
        assertEquals(0xFFE3EFEF, state.theme.keyBg);
        assertEquals(0xFF1F2937, state.theme.keyFg);
        assertEquals(0xFF0F766E, state.theme.actionBg);
        assertEquals(0xFFFFFFFF, state.theme.actionFg);
        assertEquals("solid", state.theme.style);
    }

    @Test
    public void switchingThemesReparsesFreshAndDarkSnapshots() throws Exception {
        EngineState state = new EngineState();
        skipLayoutLoad(state);
        state.applyFull(freshJson(), null);
        assertEquals(0xFFF8FAFC, state.theme.bg1);

        state.applyFull(mochaJson(), null);
        assertTrue(state.themeParsed);
        assertEquals("catppuccin_mocha", state.theme.key);
        assertTrue(state.theme.dark);
        assertEquals(0xFF1E1E2E, state.theme.bg1);
        assertEquals(0xFF89B4FA, state.theme.actionBg);
        assertEquals(0xFF1E1E2E, state.theme.actionFg);

        state.applyFull(freshJson(), null);
        assertEquals("fresh", state.theme.key);
        assertFalse(state.theme.dark);
        assertEquals(0xFFF8FAFC, state.theme.bg1);
        assertEquals(0xFF0F766E, state.theme.actionBg);
    }
}
