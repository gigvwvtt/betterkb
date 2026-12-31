package ru.betterkb.mobile.panels;

/** Pure search query state for the emoji panel's compact query keyboard. */
public final class EmojiQuery {
    public static final int MAX_LENGTH = 32;
    public static final int LANG_RU = 0;
    public static final int LANG_EN = 1;

    private String text = "";
    private int language = LANG_RU;

    public String text() {
        return text;
    }

    public int language() {
        return language;
    }

    public void setLanguage(int language) {
        this.language = language == LANG_EN ? LANG_EN : LANG_RU;
    }

    public void reset(int language) {
        text = "";
        setLanguage(language);
    }

    public boolean isEmpty() {
        return text.isEmpty();
    }

    public boolean appendChar(char c) {
        if (!Character.isLetterOrDigit(c)) return false;
        if (text.length() >= MAX_LENGTH) return false;
        text += Character.toLowerCase(c);
        return true;
    }

    public boolean appendSpace() {
        if (text.length() >= MAX_LENGTH || text.endsWith(" ")) return false;
        text += " ";
        return true;
    }

    public boolean backspace() {
        if (text.isEmpty()) return false;
        int end = text.offsetByCodePoints(0, text.codePointCount(0, text.length()) - 1);
        text = text.substring(0, end);
        return true;
    }
}
