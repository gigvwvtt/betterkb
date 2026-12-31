package ru.betterkb.mobile.panels;

import ru.betterkb.mobile.engine.Engine;

import java.util.List;

/** Pure clipboard-panel input, title and pin-state mapping for the renderer. */
public final class ClipboardPanelState {
    public static final int NONE = 0;
    public static final int PASTE = 4;
    public static final int CLEAR = 5;
    public static final int CARD = 10;
    public static final int PIN = 11;

    private ClipboardPanelState() {}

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
