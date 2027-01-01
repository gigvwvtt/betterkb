package ru.betterkb.mobile.settings.variant;

import java.util.ArrayList;
import java.util.List;

/** Pure active/hidden and drag-reorder helpers for quick actions. */
public final class VariantFinalQuickModel {
    private VariantFinalQuickModel() {
    }

    public static List<String> active(List<String> saved, String[] all) {
        List<String> out = new ArrayList<>();
        if (all == null) return out;
        if (saved != null) {
            for (String action : saved) {
                if (contains(all, action) && !out.contains(action)) out.add(action);
            }
        }
        return out;
    }

    public static List<String> hidden(List<String> active, String[] all) {
        List<String> out = new ArrayList<>();
        if (all == null) return out;
        List<String> current = active == null ? new ArrayList<>() : active;
        for (String action : all) {
            if (!current.contains(action)) out.add(action);
        }
        return out;
    }

    public static List<String> hide(List<String> active, String action) {
        List<String> out = new ArrayList<>(active == null ? new ArrayList<>() : active);
        out.remove(action);
        return out;
    }

    public static List<String> restore(List<String> active, String action, String[] all) {
        List<String> out = new ArrayList<>(active == null ? new ArrayList<>() : active);
        if (contains(all, action) && !out.contains(action)) out.add(action);
        return out;
    }

    public static List<String> move(List<String> active, int from, int to) {
        List<String> out = new ArrayList<>(active == null ? new ArrayList<>() : active);
        if (from < 0 || from >= out.size()) return out;
        if (to < 0 || to >= out.size()) return out;
        String item = out.remove(from);
        out.add(to, item);
        return out;
    }

    /** Converts a gap index in the original row list to a final move target. */
    public static int destinationForGap(int from, int gap, int size) {
        if (size <= 0) return 0;
        int dest = gap;
        if (from >= 0 && dest > from) dest--;
        return Math.max(0, Math.min(size - 1, dest));
    }

    private static boolean contains(String[] all, String value) {
        if (all == null || value == null) return false;
        for (String item : all) if (value.equals(item)) return true;
        return false;
    }
}
