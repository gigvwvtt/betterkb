package ru.betterkb.mobile.settings.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.core.Screen;

public class SettingsSearchIndexTest {
    private static SettingsSearchIndex.StringProvider provider() {
        return res -> "S" + res;
    }

    @Test
    public void debugEntriesAreReleaseGated() {
        List<SearchEntry> release = new SettingsSearchIndex(provider(), false).all();
        List<SearchEntry> debug = new SettingsSearchIndex(provider(), true).all();
        assertFalse(release.isEmpty());
        assertTrue(debug.size() > release.size());
        boolean releaseHasDeveloper = release.stream()
                .anyMatch(e -> e.screen == Screen.DEVELOPER);
        boolean debugHasDeveloper = debug.stream()
                .anyMatch(e -> e.screen == Screen.DEVELOPER);
        assertFalse("release index hides developer routes", releaseHasDeveloper);
        assertTrue("debug index exposes developer routes", debugHasDeveloper);
        assertFalse(release.stream().anyMatch(e -> "share_logs".equals(e.anchor)));
        assertTrue(debug.stream().anyMatch(e -> "share_logs".equals(e.anchor)));
    }

    @Test
    public void indexIsCachedAndSearchFindsAnchorsAndMatches() {
        SettingsSearchIndex index = new SettingsSearchIndex(provider(), true);
        List<SearchEntry> first = index.all();
        assertSame(first, index.all());
        assertTrue(index.search(null).isEmpty());
        assertTrue(index.search("   ").isEmpty());
        String themeKeyword = "S" + R.string.variant_final_theme_section;
        List<SearchEntry> themeMatches = index.search(themeKeyword);
        assertFalse(themeMatches.isEmpty());
        assertTrue(themeMatches.stream().anyMatch(e -> e.screen == Screen.APPEARANCE
                && "control:theme".equals(e.anchor)));
        List<SearchEntry> gestureToggle = index.search(
                "S" + R.string.variant_final_gesture_swipe_typing);
        assertTrue(gestureToggle.stream().anyMatch(e -> e.screen == Screen.GESTURES
                && "toggle:swipe_typing".equals(e.anchor)));
        assertTrue(gestureToggle.stream().allMatch(e -> e.subtitle != null));
    }

    @Test
    public void searchMatcherIsCaseInsensitiveAndHighlightsFirstRange() {
        assertTrue(SearchMatcher.matches("Appearance", "  APPEAR "));
        assertFalse(SearchMatcher.matches("Appearance", "theme"));
        int[] range = SearchMatcher.range("Sound and vibration", "AND");
        assertNotNull(range);
        assertEquals(6, range[0]);
        assertEquals(9, range[1]);
    }
}
