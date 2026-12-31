package ru.betterkb.mobile.ui;

import android.app.Dialog;
import android.content.Context;

import ru.betterkb.mobile.KeyboardView;

/** Stable entry point for keyboard dialogs, delegating to focused dialog classes. */
public final class UiDialogs {
    private UiDialogs() {}

    public static void showDialog(Dialog dialog, Context c, KeyboardView kv) {
        DialogChrome.showDialog(dialog, c, kv);
    }

    public static void showThemes(Context c, KeyboardView kv) {
        ThemePickerDialog.showThemes(c, kv);
    }

    public static void showEmoji(Context c, KeyboardView kv) {
        EmojiDialog.showEmoji(c, kv);
    }

    public static void showClipboard(Context c, KeyboardView kv) {
        ClipboardDialog.showClipboard(c, kv);
    }

    public static void showEditor(Context c, KeyboardView kv) {
        EditorDialog.showEditor(c, kv);
    }

    public static void showLauncher(Context c, KeyboardView kv) {
        LauncherDialog.showLauncher(c, kv);
    }

    public static void showCandidatePopover(Context c, KeyboardView kv, String pressedWord) {
        CandidatePopoverDialog.showCandidatePopover(c, kv, pressedWord);
    }

    public static void showDictionary(Context c, KeyboardView kv) {
        DictionaryDialogs.showDictionary(c, kv);
    }

    public static void showLearnedWords(Context c, KeyboardView kv) {
        DictionaryDialogs.showLearnedWords(c, kv);
    }
}
