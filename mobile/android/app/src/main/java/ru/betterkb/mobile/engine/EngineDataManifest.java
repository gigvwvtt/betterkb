package ru.betterkb.mobile.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Generated APK asset manifest for the public engine data pack. Lists each
 * staged file with its group, byte size and SHA-256 so runtime staging can
 * copy only needed groups and skip unchanged files across updates.
 */
final class EngineDataManifest {
    static final String ASSET_PATH = "engine_manifest.tsv";
    private static final String HEADER = "betterkb-engine-manifest\t1";

    static final class Entry {
        final String group;
        final String path;
        final long bytes;
        final String sha256;

        Entry(String group, String path, long bytes, String sha256) {
            this.group = group;
            this.path = path;
            this.bytes = bytes;
            this.sha256 = sha256;
        }
    }

    private final List<Entry> entries;
    private final Map<String, Entry> byPath;
    private final Set<String> groups;

    private EngineDataManifest(List<Entry> entries, Map<String, Entry> byPath, Set<String> groups) {
        this.entries = Collections.unmodifiableList(entries);
        this.byPath = Collections.unmodifiableMap(byPath);
        this.groups = Collections.unmodifiableSet(groups);
    }

    static EngineDataManifest parse(String text) {
        if (text == null) throw new IllegalArgumentException("manifest is null");
        List<Entry> entries = new ArrayList<>();
        Map<String, Entry> byPath = new LinkedHashMap<>();
        Set<String> groups = new LinkedHashSet<>();
        boolean headerSeen = false;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.endsWith("\r")) line = line.substring(0, line.length() - 1);
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (!headerSeen) {
                if (!HEADER.equals(line)) {
                    throw new IllegalArgumentException("unsupported manifest header at line " + (i + 1));
                }
                headerSeen = true;
                continue;
            }
            String[] cols = line.split("\t", -1);
            if (cols.length != 4) {
                throw new IllegalArgumentException("bad manifest columns at line " + (i + 1));
            }
            String group = cols[0].trim();
            String path = cols[1].trim();
            String bytesRaw = cols[2].trim();
            String sha = cols[3].trim().toLowerCase(Locale.ROOT);
            if (group.isEmpty() || !validPath(path)) {
                throw new IllegalArgumentException("bad manifest path at line " + (i + 1));
            }
            long bytes;
            try {
                bytes = Long.parseLong(bytesRaw);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("bad manifest size at line " + (i + 1), ex);
            }
            if (bytes <= 0L || !validSha256(sha)) {
                throw new IllegalArgumentException("bad manifest size/hash at line " + (i + 1));
            }
            if (byPath.containsKey(path)) {
                throw new IllegalArgumentException("duplicate manifest path: " + path);
            }
            Entry entry = new Entry(group, path, bytes, sha);
            entries.add(entry);
            byPath.put(path, entry);
            groups.add(group);
        }
        if (!headerSeen || entries.isEmpty()) {
            throw new IllegalArgumentException("engine data manifest is empty");
        }
        return new EngineDataManifest(entries, byPath, groups);
    }

    private static boolean validPath(String path) {
        if (path.isEmpty() || path.startsWith("/") || path.contains("\\")) return false;
        String[] parts = path.split("/", -1);
        for (String part : parts) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) return false;
        }
        return true;
    }

    private static boolean validSha256(String sha) {
        if (sha.length() != 64) return false;
        for (int i = 0; i < sha.length(); i++) {
            char c = sha.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
            if (!hex) return false;
        }
        return true;
    }

    List<Entry> entries() {
        return entries;
    }

    Set<String> groups() {
        return groups;
    }

    Entry entry(String path) {
        return byPath.get(path);
    }

    List<String> missingGroups(Set<String> requested) {
        List<String> missing = new ArrayList<>();
        for (String group : requested) {
            if (!groups.contains(group)) missing.add(group);
        }
        Collections.sort(missing);
        return missing;
    }

    List<Entry> select(Set<String> requested) {
        List<Entry> selected = new ArrayList<>();
        for (Entry entry : entries) {
            if (requested.contains(entry.group)) selected.add(entry);
        }
        return selected;
    }
}
