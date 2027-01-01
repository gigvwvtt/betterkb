package ru.betterkb.mobile.settings.variant;

import java.util.Locale;

/** Pure case-insensitive search matching and highlight ranges. */
public final class VariantFinalSearch {
    private VariantFinalSearch() {
    }

    public static boolean matches(String haystack, String query) {
        if (haystack == null) return false;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return false;
        return haystack.toLowerCase(Locale.ROOT).contains(q);
    }

    /** Returns {start, end} of the first match, or null when there is none. */
    public static int[] range(String text, String query) {
        if (text == null) return null;
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return null;
        int start = text.toLowerCase(Locale.ROOT).indexOf(q.toLowerCase(Locale.ROOT));
        if (start < 0) return null;
        return new int[]{start, Math.min(text.length(), start + q.length())};
    }
}
