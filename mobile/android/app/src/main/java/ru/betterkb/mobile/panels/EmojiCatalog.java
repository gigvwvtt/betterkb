package ru.betterkb.mobile.panels;

import android.content.Context;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Emoji categories and keyword/Russian-rule search for the emoji keyboard panel. */
public final class EmojiCatalog {
    public static final String[] CATEGORY_KEYS = {
            "face", "flower", "cake", "car", "ball", "crown", "triangle", "flag"
    };
    public static final String[] CATEGORY_ICONS = {
            "😀", "🌸", "🎂", "🚗", "⚽", "👑", "🔺", "🚩"
    };

    private final Map<String, List<String>> categories = new LinkedHashMap<>();
    private final List<String[]> ruRules = new ArrayList<>();

    private EmojiCatalog() {
    }

    public static EmojiCatalog load(Context context) {
        EmojiCatalog catalog = new EmojiCatalog();
        String json = readAsset(context, "data/emojis.json");
        if (!json.isEmpty()) {
            try {
                JSONObject root = new JSONObject(json);
                for (String key : CATEGORY_KEYS) {
                    JSONArray arr = root.optJSONArray(key);
                    List<String> list = new ArrayList<>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            String value = arr.optString(i, "");
                            if (!value.isEmpty()) list.add(value);
                        }
                    }
                    if (!list.isEmpty()) catalog.categories.put(key, list);
                }
            } catch (Exception ignored) {
            }
        }
        String rules = readAsset(context, "data/emoji_rules.tsv");
        if (!rules.isEmpty()) {
            for (String line : rules.split("\n")) {
                String[] parts = line.split("\t");
                if (parts.length >= 3 && !parts[1].isEmpty() && !parts[2].isEmpty()) {
                    catalog.ruRules.add(new String[]{parts[1].toLowerCase(Locale.ROOT), parts[2]});
                }
            }
        }
        return catalog;
    }

    private static String readAsset(Context context, String path) {
        try (InputStream in = context.getAssets().open(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        } catch (Exception e) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("exception.emoji_asset_load");
                DebugLog.w("betterkb.panel", "ev=exception.emoji_asset_load path=" + path, e);
            }
            return "";
        }
    }

    public int categoryCount() {
        return categories.size();
    }

    public String categoryKey(int index) {
        int i = 0;
        for (String key : categories.keySet()) {
            if (i == index) return key;
            i++;
        }
        return "";
    }

    public List<String> category(int index) {
        int i = 0;
        for (Map.Entry<String, List<String>> entry : categories.entrySet()) {
            if (i == index) return entry.getValue();
            i++;
        }
        return new ArrayList<>();
    }

    public List<String> search(Engine engine, String query, int limit) {
        List<String> out = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return out;
        Set<String> seen = new LinkedHashSet<>();
        if (engine != null) {
            for (String emoji : engine.emojiSearch(q, limit)) {
                if (seen.add(emoji)) out.add(emoji);
                if (out.size() >= limit) return out;
            }
        }
        for (String[] rule : ruRules) {
            String word = rule[0];
            if (word.startsWith(q) || q.startsWith(word)) {
                if (seen.add(rule[1])) out.add(rule[1]);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }
}
