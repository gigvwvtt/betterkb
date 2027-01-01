package ru.betterkb.mobile.input;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.betterkb.mobile.engine.DataAssets;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;

/** Long-press accent alternatives loaded from data/accents.tsv. */
public final class Accents {
    private static Accents instance;
    private final Map<String, Map<String, List<String>>> byLang = new HashMap<>();

    private Accents(Context context) {
        try (InputStream in = DataAssets.open(context, "accents.tsv");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\t");
                if (p.length < 3) continue;
                List<String> list = new ArrayList<>();
                for (int i = 2; i < p.length; i++) {
                    if (!p[i].isEmpty()) list.add(p[i]);
                }
                Map<String, List<String>> langMap = byLang.get(p[0]);
                if (langMap == null) {
                    langMap = new HashMap<>();
                    byLang.put(p[0], langMap);
                }
                langMap.put(p[1], list);
            }
        } catch (Exception ex) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("exception.accents_load");
                DebugLog.w("betterkb.input", "ev=exception.accents_load", ex);
            }
        }
    }

    public static synchronized Accents get(Context context) {
        if (instance == null) instance = new Accents(context.getApplicationContext());
        return instance;
    }

    public boolean hasOptions(String lang, String base, String hint) {
        if (hint != null && !hint.isEmpty()) return true;
        return hasAlternatives(lang, base);
    }

    public List<String> options(String lang, String base, String hint) {
        return HoldOptions.merge(hint, alternatives(lang, base));
    }

    public boolean hasAlternatives(String lang, String base) {
        if (base == null || base.length() != 1) return false;
        Map<String, List<String>> langMap = byLang.get(lang);
        if (langMap != null) {
            List<String> direct = langMap.get(base);
            if (direct != null && !direct.isEmpty()) return true;
            String lower = base.toLowerCase(Locale.ROOT);
            if (!lower.equals(base)) {
                List<String> low = langMap.get(lower);
                if (low != null && !low.isEmpty()) return true;
            }
        }
        if ("ru".equals(lang)) {
            return "ь".equals(base) || "Ь".equals(base) || "е".equals(base) || "Е".equals(base);
        }
        return false;
    }

    public List<String> alternatives(String lang, String base) {
        if (base == null || base.length() != 1) return new ArrayList<>();
        List<String> out = new ArrayList<>();
        Map<String, List<String>> langMap = byLang.get(lang);
        if (langMap != null) {
            List<String> direct = langMap.get(base);
            if (direct != null) out.addAll(direct);
            if (out.isEmpty()) {
                String lower = base.toLowerCase(Locale.ROOT);
                List<String> low = langMap.get(lower);
                if (low != null) {
                    for (String s : low) out.add(s.toUpperCase(Locale.ROOT));
                }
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
