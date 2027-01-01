package ru.betterkb.mobile.ui;

/** Open-licensed keyboard fonts with Latin and Cyrillic coverage. */
public final class KeyboardFonts {
    public static final String PREFS_KEY = "keyboard_font";
    public static final String DEFAULT_FILE = "Manrope-Medium.ttf";

    public static final class Entry {
        public final String key;
        public final String name;
        public final String file;
        /** Matching bold asset in the same family, or null for synthetic bold. */
        public final String boldFile;
        public final boolean selectable;

        Entry(String key, String name, String file, String boldFile, boolean selectable) {
            this.key = key;
            this.name = name;
            this.file = file;
            this.boldFile = boldFile;
            this.selectable = selectable;
        }
    }

    private static final Entry[] ALL = {
            new Entry("MANROPE_MEDIUM", "Manrope Medium", "Manrope-Medium.ttf", "Manrope-Bold.ttf", true),
            new Entry("MANROPE_SEMIBOLD", "Manrope SemiBold", "Manrope-SemiBold.ttf", "Manrope-Bold.ttf", true),
            new Entry("MANROPE_BOLD", "Manrope Bold", "Manrope-Bold.ttf", "Manrope-Bold.ttf", true),
            new Entry("ROBOTO_LIGHT", "Roboto Light", "Roboto-Light.ttf", "Roboto-Bold.ttf", true),
            new Entry("ROBOTO_REGULAR", "Roboto Regular", "Roboto-Regular.ttf", "Roboto-Bold.ttf", true),
            new Entry("ROBOTO_MEDIUM", "Roboto Medium", "Roboto-Medium.ttf", "Roboto-Bold.ttf", true),
            new Entry("ROBOTO_BOLD", "Roboto Bold", "Roboto-Bold.ttf", "Roboto-Bold.ttf", true),
            new Entry("FIRA_SANS", "Fira Sans", "FiraSans-Regular.ttf", null, true),
            new Entry("MONTSERRAT", "Montserrat", "Montserrat-Regular.ttf", null, true),
            new Entry("OSWALD", "Oswald", "Oswald-Regular.ttf", null, true),
            new Entry("TITILLIUM", "Titillium Web", "TitilliumWeb-Regular.ttf", null, false),
            new Entry("ZILLA_SLAB", "Zilla Slab", "ZillaSlab-Medium.ttf", null, false),
    };

    private KeyboardFonts() {}

    public static Entry[] all() {
        return ALL.clone();
    }

    public static Entry[] selectable() {
        int count = 0;
        for (Entry e : ALL) if (e.selectable) count++;
        Entry[] out = new Entry[count];
        int i = 0;
        for (Entry e : ALL) if (e.selectable) out[i++] = e;
        return out;
    }

    public static String defaultFile() {
        return DEFAULT_FILE;
    }

    public static String normalize(String file) {
        if (file != null) {
            String wanted = file.trim();
            String withExt = wanted.endsWith(".ttf") ? wanted : wanted + ".ttf";
            for (Entry e : ALL) {
                if (e.selectable && (e.file.equalsIgnoreCase(withExt)
                        || e.name.equalsIgnoreCase(wanted)
                        || e.key.equalsIgnoreCase(wanted))) {
                    return e.file;
                }
            }
        }
        return DEFAULT_FILE;
    }

    public static Entry findSelectable(String file) {
        String normalized = normalize(file);
        for (Entry e : ALL) {
            if (e.selectable && e.file.equals(normalized)) return e;
        }
        return null;
    }

    public static String displayName(String file) {
        Entry e = findSelectable(file);
        return e != null ? e.name : "Manrope Medium";
    }

    /** Returns the same-family bold asset, or null when synthetic bold is needed. */
    public static String boldFileFor(String file) {
        Entry e = findSelectable(file);
        return e != null ? e.boldFile : null;
    }
}
