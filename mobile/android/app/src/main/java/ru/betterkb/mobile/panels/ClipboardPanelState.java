package ru.betterkb.mobile.panels;

import ru.betterkb.mobile.engine.Engine;

import java.util.List;

/** Pure clipboard-panel input, title, footer and pin-state mapping for the renderer. */
public final class ClipboardPanelState {
    public static final int NONE = 0;
    public static final int PASTE = 4;
    public static final int CLEAR = 5;
    public static final int CARD = 10;
    public static final int PIN = 11;
    public static final float SWIPE_HINT_HEIGHT_DP = 18f;
    public static final float CARD_TEXT_PIN_GAP_DP = 8f;

    /** Measures rendered text width without depending on Android Paint in pure tests. */
    public interface WidthMeasure {
        float width(String text);
    }

    private ClipboardPanelState() {}

    public static boolean showsSwipeHint(boolean clipboardPro, int entryCount) {
        return clipboardPro && entryCount > 1;
    }

    public static float footerHeightPx(boolean showHint, float density) {
        return showHint ? SWIPE_HINT_HEIGHT_DP * density : 0f;
    }

    public static float listBottom(float bottom, boolean showHint, float density) {
        return bottom - footerHeightPx(showHint, density);
    }

    public static float hintCenterY(float bottom, boolean showHint, float density) {
        float footer = footerHeightPx(showHint, density);
        return listBottom(bottom, showHint, density) + footer / 2f;
    }

    public static float cardTextRight(float pinLeft, float density) {
        return pinLeft - CARD_TEXT_PIN_GAP_DP * density;
    }

    public static String ellipsize(String text, float maxWidth, float ellipsisWidth,
                                   WidthMeasure measure) {
        if (text == null || text.isEmpty()) return "";
        if (measure == null) return text;
        if (maxWidth <= 0f) return "";
        if (measure.width(text) <= maxWidth) return text;
        String ellipsis = "\u2026";
        if (ellipsisWidth > maxWidth) return "";
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            String candidate = text.substring(0, mid) + ellipsis;
            if (measure.width(candidate) <= maxWidth) lo = mid;
            else hi = mid - 1;
        }
        return lo == 0 ? ellipsis : text.substring(0, lo) + ellipsis;
    }

    public static boolean showsPin(boolean clipboardPro) {
        return clipboardPro;
    }

    public static int touchKind(boolean clipboardMode, boolean clipboardPro,
                                boolean onPaste, boolean onClear,
                                boolean onCard, boolean onPin) {
        if (!clipboardMode) return NONE;
        if (onPaste) return PASTE;
        if (onClear) return CLEAR;
        if (!onCard) return NONE;
        return showsPin(clipboardPro) && onPin ? PIN : CARD;
    }

    public static String cardTitle(String text, boolean clipboardPro,
                                   boolean pinned, String marker) {
        String shown = text == null ? "" : text.replace('\n', ' ');
        if (clipboardPro && pinned && !shown.isEmpty()
                && marker != null && !marker.isEmpty()) {
            return marker + " " + shown;
        }
        return shown;
    }

    public static int pinnedCount(boolean clipboardPro, List<Engine.ClipboardEntry> entries) {
        if (!clipboardPro || entries == null) return 0;
        int count = 0;
        for (Engine.ClipboardEntry entry : entries) {
            if (entry != null && entry.pinned) count++;
        }
        return count;
    }

    public static boolean clearKeepsPinned(boolean clipboardPro) {
        return clipboardPro;
    }
}
