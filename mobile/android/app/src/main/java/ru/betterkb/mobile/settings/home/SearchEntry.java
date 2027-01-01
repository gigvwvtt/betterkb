package ru.betterkb.mobile.settings.home;

import java.util.Locale;

import ru.betterkb.mobile.settings.core.Screen;

/** One searchable entry in the settings index. */
public final class SearchEntry {
    public final String title;
    public final String subtitle;
    public final String haystack;
    public final Screen screen;
    public final String anchor;

    public SearchEntry(String title, String subtitle, String haystack, Screen screen,
            String anchor) {
        this.title = title;
        this.subtitle = subtitle;
        this.haystack = haystack == null ? "" : haystack.toLowerCase(Locale.ROOT);
        this.screen = screen;
        this.anchor = anchor;
    }
}
