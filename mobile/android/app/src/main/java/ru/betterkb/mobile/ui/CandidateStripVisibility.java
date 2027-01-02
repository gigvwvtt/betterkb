package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.panels.PanelMode;

/** Pure decision for the candidate strip height and its bounded reveal transition. */
public final class CandidateStripVisibility {
    public static final float HEIGHT_DP = 30f;

    private CandidateStripVisibility() {}

    public static boolean shouldShow(PanelMode mode, boolean hasCandidates,
                                     boolean hasContextFix, boolean hasFeedback,
                                     boolean emojiSearchAvailable) {
        if (hasFeedback) return true;
        if (mode == PanelMode.LETTERS) return hasCandidates || hasContextFix;
        if (mode == PanelMode.EMOJI) return emojiSearchAvailable;
        return false;
    }

    public static float heightPx(boolean visible, float density) {
        return visible ? HEIGHT_DP * density : 0f;
    }
}
