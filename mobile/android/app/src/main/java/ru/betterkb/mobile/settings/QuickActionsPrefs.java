package ru.betterkb.mobile.settings;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Persistent order and enabled state for the keyboard quick actions. */
public final class QuickActionsPrefs {
    public static final String PREFS = "betterkb_ui";
    public static final String KEY = "quick_actions";
    public static final String[] ACTIONS =
            {"clipboard", "editor", "launcher", "themes", "settings", "snippets"};
    public static final String[] DEFAULT_ACTIONS =
            {"clipboard", "editor", "launcher", "themes", "settings"};

    private QuickActionsPrefs() {
    }

    public static List<String> defaultOrder() {
        return new ArrayList<>(Arrays.asList(DEFAULT_ACTIONS));
    }

    public static List<String> parse(String stored) {
        if (stored == null) return defaultOrder();
        List<String> out = new ArrayList<>();
        String trimmed = stored.trim();
        if (trimmed.isEmpty()) return out;
        Set<String> seen = new LinkedHashSet<>();
        for (String part : trimmed.split(",", -1)) {
            String id = part.trim();
            if (id.isEmpty() || seen.contains(id)) continue;
            if (!isKnown(id)) continue;
            seen.add(id);
            out.add(id);
        }
        return out;
    }

    public static String serialize(List<String> actions) {
        if (actions == null || actions.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        for (String action : actions) {
            if (out.length() > 0) out.append(',');
            out.append(action);
        }
        return out.toString();
    }

    public static List<String> load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.contains(KEY)) return defaultOrder();
        return parse(prefs.getString(KEY, ""));
    }

    public static void save(Context context, List<String> actions) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY, serialize(actions)).apply();
    }

    public static boolean isKnown(String action) {
        if (action == null) return false;
        for (String known : ACTIONS) {
            if (known.equals(action)) return true;
        }
        return false;
    }
}
