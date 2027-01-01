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
        if (source == null) return out;
        String needle = normalize(query).toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) {
            out.addAll(source);
            return out;
        }
        for (String item : source) {
            if (item != null && item.toLowerCase(Locale.ROOT).contains(needle)) out.add(item);
        }
        return out;
    }

    public static int tabForResult(AddResult result) {
        if (result == AddResult.EXISTS_BLOCKED) return 1;
        if (result == AddResult.EXISTS_LEARNED) return 2;
        return 0;
    }
}
