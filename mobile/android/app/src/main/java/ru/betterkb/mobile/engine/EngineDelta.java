package ru.betterkb.mobile.engine;

/** Pure text-delta application used by the fast engine refresh path. */
public final class EngineDelta {
    private EngineDelta() {}

    /** Applies a native UTF-16 prefix delta; returns null when the base text mismatches. */
    public static String applyTextDelta(String oldText, int prefix, int oldLen, String suffix) {
        if (oldText == null || suffix == null) return null;
        if (oldLen < 0 || oldText.length() != oldLen) return null;
        if (prefix < 0 || prefix > oldLen) return null;
        if (prefix == oldText.length()) {
            return suffix.isEmpty() ? oldText : oldText.concat(suffix);
        }
        String head = oldText.substring(0, prefix);
        return suffix.isEmpty() ? head : head.concat(suffix);
    }
}
