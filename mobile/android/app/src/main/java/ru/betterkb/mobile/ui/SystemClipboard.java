package ru.betterkb.mobile.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

/** Reads and writes the Android primary clipboard for the editor panel and dialogs. */
public final class SystemClipboard {
    private SystemClipboard() {}

    public static String systemClipboardText(Context c) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) return "";
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return "";
        CharSequence cs = clip.getItemAt(0).coerceToText(c);
        return cs == null ? "" : cs.toString();
    }

    public static void setSystemClipboard(Context c, String text) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && text != null && !text.isEmpty()) {
            cm.setPrimaryClip(ClipData.newPlainText("betterkb", text));
        }
    }
}
