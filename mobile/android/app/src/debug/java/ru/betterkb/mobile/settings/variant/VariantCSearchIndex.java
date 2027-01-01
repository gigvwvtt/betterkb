package ru.betterkb.mobile.settings.variant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pure filtering for the variant C search index. */
public final class VariantCSearchIndex {
    public static final class Entry {
        public final String title;
        public final String subtitle;
        public final String keywords;
        public final String screen;
        public final String anchor;
        public final boolean advanced;

        public Entry(String title, String subtitle, String keywords,
                String screen, String anchor, boolean advanced) {
            this.title = title == null ? "" : title;
            this.subtitle = subtitle == null ? "" : subtitle;
            this.keywords = keywords == null ? "" : keywords;
            this.screen = screen == null ? "" : screen;
            this.anchor = anchor == null ? "" : anchor;
            this.advanced = advanced;
        }
    }

    private VariantCSearchIndex() {}

    public static String normalize(String query) {
        if (query == null) return "";
        return query.trim().toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    public static List<Entry> filter(List<Entry> entries, String query) {
        List<Entry> out = new ArrayList<>();
        String q = normalize(query);
        if (q.isEmpty() || entries == null) return out;
        for (Entry entry : entries) {
            if (entry != null && matches(entry, q)) out.add(entry);
        }
        return out;
    }

    public static boolean matches(Entry entry, String normalizedQuery) {
        if (entry == null) return false;
        String q = normalizedQuery == null ? "" : normalizedQuery;
        if (q.isEmpty()) return false;
        return contains(entry.title, q)
                || contains(entry.subtitle, q)
                || contains(entry.keywords, q);
    }

    private static boolean contains(String field, String q) {
        return field != null && !field.isEmpty()
                && field.toLowerCase(Locale.ROOT).replace('ё', 'е').contains(q);
    }
}
