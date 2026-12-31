package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.engine.Engine;

/** Pure eligibility rules for slide-modifier gestures. */
public final class SlideModifier {
    private static final int SHIFT_ICON = 0x21E7;

    private SlideModifier() {}

    public static boolean isModifierKey(Engine.Key key) {
        if (key == null) return false;
        if (key.kind == 2 || key.kind == 15) return true;
        if (key.kind == 17) {
            return "symbols".equals(key.label) || "ABC".equals(key.label);
        }
        return false;
    }

    public static boolean isTarget(Engine.Key start, Engine.Key target) {
        if (start == null || target == null || target.label == null || target.label.isEmpty()) {
            return false;
        }
        if (target.label.codePointCount(0, target.label.length()) != 1) return false;
        int cp = target.label.codePointAt(0);
        if (start.kind == 2) {
            return target.kind == 1 && Character.isLetter(cp);
        }
        if (target.kind == 1 || target.kind == 13 || target.kind == 14) {
            return cp != SHIFT_ICON;
        }
        return false;
    }
}
