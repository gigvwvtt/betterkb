package ru.betterkb.mobile.settings.variant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pure search/filter/add classification for the dictionary screen. */
public final class VariantFinalDictionary {
    public enum AddResult {
        EMPTY,
        EXISTS_USER,
        EXISTS_BLOCKED,
        EXISTS_LEARNED,
        NEW_WORD
    }

    private VariantFinalDictionary() {
    }

    public static String normalize(String raw) {
        return raw == null ? "" : raw.trim();
    }

    public static boolean containsIgnoreCase(List<String> words, String word) {
        if (words == null || word == null) return false;
        String wanted = word.trim();
        if (wanted.isEmpty()) return false;
        for (String item : words) {
            if (item != null && item.equalsIgnoreCase(wanted)) return true;
        }
        return false;
    }

    public static AddResult classify(String raw, List<String> user, List<String> blocked,
            List<String> learned) {
        String word = normalize(raw);
        if (word.isEmpty()) return AddResult.EMPTY;
        if (containsIgnoreCase(user, word)) return AddResult.EXISTS_USER;
        if (containsIgnoreCase(blocked, word)) return AddResult.EXISTS_BLOCKED;
        if (containsIgnoreCase(learned, word)) return AddResult.EXISTS_LEARNED;
        return AddResult.NEW_WORD;
    }

    public static List<String> filter(List<String> source, String query) {
        List<String> out = new ArrayList<>();
        filterInto(source, null, query, out);
        return out;
    }

    /** Reuses an output list to avoid per-keystroke allocations while filtering. */
    public static void filterInto(List<String> source, List<String> lowerSource, String query,
            List<String> out) {
        if (out == null) return;
        out.clear();
        if (source == null || source.isEmpty()) return;
        String needle = normalize(query).toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) {
            out.addAll(source);
            return;
        }
        boolean useLower = lowerSource != null && lowerSource.size() == source.size();
        for (int i = 0; i < source.size(); i++) {
            String item = source.get(i);
            if (item == null) continue;
            String haystack = useLower ? lowerSource.get(i) : null;
            if (haystack == null) haystack = item.toLowerCase(Locale.ROOT);
            if (haystack.contains(needle)) out.add(item);
        }
    }

    /** Precomputes lowercase keys once per tab page for fast repeated filtering. */
    public static void fillLower(List<String> source, List<String> out) {
        if (out == null) return;
        out.clear();
        if (source == null) return;
        for (String item : source) {
            out.add(item == null ? "" : item.toLowerCase(Locale.ROOT));
        }
    }

    public static int tabForResult(AddResult result) {
        if (result == AddResult.EXISTS_BLOCKED) return 1;
        if (result == AddResult.EXISTS_LEARNED) return 2;
        return 0;
    }
}
