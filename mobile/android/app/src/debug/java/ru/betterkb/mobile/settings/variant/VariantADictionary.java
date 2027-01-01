package ru.betterkb.mobile.settings.variant;

import java.util.List;
import java.util.Locale;

/** Pure lookup rules for the variant A dictionary search field. */
final class VariantADictionary {
    static final class Lookup {
        final String word;
        final boolean user;
        final boolean blocked;
        final boolean learned;

        Lookup(String word, boolean user, boolean blocked, boolean learned) {
            this.word = word;
            this.user = user;
            this.blocked = blocked;
            this.learned = learned;
        }

        boolean found() {
            return word != null && !word.isEmpty()
                    && (user || blocked || learned);
        }
    }

    private VariantADictionary() {}

    static String normalizeWord(String raw) {
        if (raw == null) return "";
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    static Lookup lookup(List<String> user, List<String> blocked, List<String> learned,
                         String raw) {
        String word = normalizeWord(raw);
        if (word.isEmpty()) return new Lookup("", false, false, false);
        String match = null;
        boolean userHit = false;
        boolean blockedHit = false;
        boolean learnedHit = false;
        String userMatch = find(user, word);
        if (userMatch != null) {
            userHit = true;
            match = userMatch;
        }
        String blockedMatch = find(blocked, word);
        if (blockedMatch != null) {
            blockedHit = true;
            if (match == null) match = blockedMatch;
        }
        String learnedMatch = find(learned, word);
        if (learnedMatch != null) {
            learnedHit = true;
            if (match == null) match = learnedMatch;
        }
        return new Lookup(match == null ? word : match, userHit, blockedHit, learnedHit);
    }

    private static String find(List<String> words, String normalized) {
        if (words == null) return null;
        for (String candidate : words) {
            if (candidate != null
                    && normalized.equals(candidate.trim().toLowerCase(Locale.ROOT))) {
                return candidate.trim();
            }
        }
        return null;
    }
}
