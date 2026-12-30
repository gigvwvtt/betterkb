package ru.betterkb.mobile;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Long-press accent alternatives loaded from data/accents.tsv. */
public final class Accents {
    private static Accents instance;
    private final Map<String, List<String>> map = new HashMap<>();

    private Accents(Context context) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                context.getAssets().open("data/accents.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\t");
                if (p.length < 3) continue;
                List<String> list = new ArrayList<>();
                for (int i = 2; i < p.length; i++) {
                    if (!p[i].isEmpty()) list.add(p[i]);
                }
                map.put(p[0] + ":" + p[1], list);
            }
        } catch (Exception ignored) {
        }
    }

    public static synchronized Accents get(Context context) {
        if (instance == null) instance = new Accents(context.getApplicationContext());
        return instance;
    }

    public List<String> alternatives(String lang, String base) {
        if (base == null || base.length() != 1) return new ArrayList<>();
        List<String> out = new ArrayList<>();
        List<String> direct = map.get(lang + ":" + base);
        if (direct != null) out.addAll(direct);
        if (out.isEmpty()) {
            String lower = base.toLowerCase(Locale.ROOT);
            List<String> low = map.get(lang + ":" + lower);
            if (low != null) {
                for (String s : low) out.add(s.toUpperCase(Locale.ROOT));
            }
        }
        if (out.isEmpty() && "ru".equals(lang)) {
            if ("ь".equals(base)) out.add("ъ");
            else if ("Ь".equals(base)) out.add("Ъ");
            else if ("е".equals(base)) out.add("ё");
            else if ("Е".equals(base)) out.add("Ё");
        }
        return out;
    }
}
