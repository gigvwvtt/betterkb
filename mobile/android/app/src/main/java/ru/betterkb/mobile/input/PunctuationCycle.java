package ru.betterkb.mobile.input;

/** Period key flick cycle: flick down/up rotates the punctuation sign. */
public final class PunctuationCycle {
    private static final String[] SYMBOLS = {
            ".", ",", "?", "!", ":", ";", "-", "—", "…", "\"", "'", "(", ")"
    };
    private int index = 0;

    public static String[] symbols() {
        return SYMBOLS.clone();
    }

    public String current() {
        return SYMBOLS[index];
    }

    public boolean isPeriodKey(String label) {
        return ".".equals(label);
    }

    public void cycle(int delta) {
        int n = SYMBOLS.length;
        index = ((index + delta) % n + n) % n;
    }

    public String takeAndReset() {
        String value = SYMBOLS[index];
        index = 0;
        return value;
    }
}
