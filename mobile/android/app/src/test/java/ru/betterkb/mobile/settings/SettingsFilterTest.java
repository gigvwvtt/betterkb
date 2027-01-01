package ru.betterkb.mobile.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SettingsFilterTest {
    @Test
    public void matchesLocalizedTitleSummaryAndKeyCaseInsensitively() {
        String title = "Двойной пробел продолжает добавлять знаки";
        String summary = "Знаки после знака препинания";
        String key = "multipleSpaceTapAddsPunctuation";
        assertTrue(SettingsFilter.matches(title, summary, key, "ПРОБЕЛ"));
        assertTrue(SettingsFilter.matches(title, summary, key, "препинания"));
        assertTrue(SettingsFilter.matches(title, summary, key, "multiplespace"));
        assertTrue(SettingsFilter.matches("Key sound volume", "0–100%", "sound_volume", "  VOLUME "));
        assertTrue(SettingsFilter.matches("Customization", "Theme, font, icons and keyboard size with live preview",
                "open_customization", "custom"));
        assertTrue(SettingsFilter.matches("Настройка вида", "Тема, шрифт, значки и размер клавиатуры с живым превью",
                "open_customization", "настройка"));
        assertFalse(SettingsFilter.matches(title, summary, key, "autocorrect"));
    }

    @Test
    public void emptyOrBlankQueryMatchesEverything() {
        assertTrue(SettingsFilter.matches("Title", "Summary", "key", ""));
        assertTrue(SettingsFilter.matches("Title", "Summary", "key", "   "));
        assertTrue(SettingsFilter.matches("Title", "Summary", "key", null));
    }

    @Test
    public void containsHandlesNullAndCyrillicCase() {
        assertFalse(SettingsFilter.contains(null, "поиск"));
        assertTrue(SettingsFilter.contains("Поиск настроек…", "поиск"));
        assertTrue(SettingsFilter.contains("Клавиатура", "клавиатура"));
        assertFalse(SettingsFilter.contains("Клавиатура", "темы"));
    }
}
