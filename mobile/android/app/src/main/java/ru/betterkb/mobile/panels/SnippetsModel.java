package ru.betterkb.mobile.panels;

import ru.betterkb.mobile.engine.Engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Pure pinned-snippet selection and bounded card-title mapping. */
public final class SnippetsModel {
    public static final int MAX_TITLE_CHARS = 80;

    private SnippetsModel() {
    }

    /** Returns pinned clipboard entries that can be reused as snippets, deduped by text. */
    public static List<Engine.ClipboardEntry> pinned(List<Engine.ClipboardEntry> entries) {
        if (entries == null || entries.isEmpty()) return Collections.emptyList();
        List<Engine.ClipboardEntry> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Engine.ClipboardEntry entry : entries) {
            if (entry == null || !entry.pinned || entry.text == null) continue;
            if (entry.text.trim().isEmpty()) continue;
            if (!seen.add(entry.text)) continue;
            out.add(entry);
        }
        return out;
    }

    public static String cardTitle(String text) {
        if (text == null) return "";
        String shown = text.replace("\r\n", " ")
                .replace('\r', ' ').replace('\n', ' ').replace('\t', ' ').trim();
        if (shown.length() <= MAX_TITLE_CHARS) return shown;
        return shown.substring(0, MAX_TITLE_CHARS - 1) + "…";
    }
}
