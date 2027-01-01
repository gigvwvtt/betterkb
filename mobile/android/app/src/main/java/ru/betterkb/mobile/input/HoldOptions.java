package ru.betterkb.mobile.input;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java long-press option merge. The key hint symbol comes first and
 * stays reachable with or without accent alternatives; duplicates are ignored
 * case-insensitively.
 */
public final class HoldOptions {
    private HoldOptions() {}

    public static List<String> merge(String hint, List<String> accents) {
        List<String> out = new ArrayList<>();
        addUnique(out, hint);
        if (accents != null) {
            for (String accent : accents) addUnique(out, accent);
        }
        return out;
    }

    public static boolean hasAny(String hint, List<String> accents) {
        if (hint != null && !hint.isEmpty()) return true;
        if (accents == null) return false;
        for (String accent : accents) {
            if (accent != null && !accent.isEmpty()) return true;
        }
        return false;
    }

    private static void addUnique(List<String> out, String value) {
        if (value == null || value.isEmpty()) return;
        for (String existing : out) {
            if (existing.equalsIgnoreCase(value)) return;
        }
        out.add(value);
    }
}
