package ru.betterkb.mobile.settings.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SettingsNavigatorTest {
    @Test
    public void pushPopTracksDirectionAndPendingAnchor() {
        SettingsNavigator nav = new SettingsNavigator();
        nav.resetToHome();
        assertEquals(Screen.HOME, nav.current());
        assertFalse(nav.canGoBack());
        nav.setPendingAnchor("toggle:sound");
        nav.push(Screen.SOUND);
        assertEquals(1, nav.direction());
        assertEquals(Screen.SOUND, nav.current());
        assertTrue(nav.canGoBack());
        assertEquals("toggle:sound", nav.takePendingAnchor());
        assertNull(nav.takePendingAnchor());
        nav.clearDirection();
        assertEquals(0, nav.direction());
        assertEquals(Screen.SOUND, nav.pop());
        assertEquals(Screen.HOME, nav.current());
        assertEquals(-1, nav.direction());
        assertEquals(Screen.HOME, nav.pop());
        assertEquals(Screen.HOME, nav.current());
    }

    @Test
    public void scrollMemoryIsPerScreenAndCanBeCleared() {
        SettingsNavigator nav = new SettingsNavigator();
        nav.resetToHome();
        nav.saveScroll(Screen.HOME, 120);
        nav.saveScroll(Screen.APPEARANCE, 480);
        assertEquals(Integer.valueOf(120), nav.scrollFor(Screen.HOME));
        assertEquals(Integer.valueOf(480), nav.scrollFor(Screen.APPEARANCE));
        assertNull(nav.scrollFor(Screen.SOUND));
        nav.clearScroll();
        assertNull(nav.scrollFor(Screen.HOME));
        assertNull(nav.scrollFor(Screen.APPEARANCE));
    }

    @Test
    public void restoreFiltersUnknownAndReleaseGatedRoutes() {
        SettingsNavigator release = new SettingsNavigator();
        release.restore(Arrays.asList("HOME", "DEVELOPER", "SOUND", "NOPE"), false);
        assertEquals(Arrays.asList("HOME", "SOUND"), release.stackNames());
        SettingsNavigator debug = new SettingsNavigator();
        debug.restore(Arrays.asList("HOME", "DEVELOPER", "NOPE"), true);
        assertEquals(Arrays.asList("HOME", "DEVELOPER"), debug.stackNames());
        SettingsNavigator empty = new SettingsNavigator();
        empty.restore(Collections.emptyList(), false);
        assertEquals(Collections.singletonList("HOME"), empty.stackNames());
    }

    @Test
    public void initialStackKeepsOrderAndFallsBackHome() {
        SettingsNavigator nav = new SettingsNavigator();
        nav.setInitialStack(Arrays.asList(Screen.APPEARANCE));
        assertEquals(Screen.APPEARANCE, nav.current());
        assertEquals(1, nav.size());
        assertFalse("themes quick action opens a single root route", nav.canGoBack());
        nav.setInitialStack(Collections.emptyList());
        assertEquals(Screen.HOME, nav.current());
        nav.clear();
        assertTrue(nav.isEmpty());
        assertEquals(Screen.HOME, nav.current());
    }
}
