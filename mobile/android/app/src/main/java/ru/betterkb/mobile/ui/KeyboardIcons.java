package ru.betterkb.mobile.ui;

import ru.betterkb.mobile.R;

/** Open Material Icons vector drawables in outline and filled styles. */
public enum KeyboardIcons {
    SHIFT_OFF(R.drawable.ic_kb_shift_off_outline, R.drawable.ic_kb_shift_off_filled),
    SHIFT_ON(R.drawable.ic_kb_shift_on_outline, R.drawable.ic_kb_shift_on_filled),
    ENTER(R.drawable.ic_kb_enter_outline, R.drawable.ic_kb_enter_filled),
    BACKSPACE(R.drawable.ic_kb_backspace_outline, R.drawable.ic_kb_backspace_filled),
    NUMBERS(R.drawable.ic_kb_numbers_outline, R.drawable.ic_kb_numbers_filled),
    EMOJI(R.drawable.ic_kb_emoji_outline, R.drawable.ic_kb_emoji_filled),
    LETTERS(R.drawable.ic_kb_letters_outline, R.drawable.ic_kb_letters_filled),
    SYMBOLS(R.drawable.ic_kb_symbols_outline, R.drawable.ic_kb_symbols_filled),
    MIC(R.drawable.ic_kb_mic_outline, R.drawable.ic_kb_mic_filled),
    CLIPBOARD(R.drawable.ic_kb_clipboard_outline, R.drawable.ic_kb_clipboard_filled),
    EDITOR(R.drawable.ic_kb_editor_outline, R.drawable.ic_kb_editor_filled),
    LAUNCHER(R.drawable.ic_kb_launcher_outline, R.drawable.ic_kb_launcher_filled),
    SETTINGS(R.drawable.ic_kb_settings_outline, R.drawable.ic_kb_settings_filled),
    THEMES(R.drawable.ic_kb_themes_outline, R.drawable.ic_kb_themes_filled);

    public final int outlinedRes;
    public final int filledRes;

    KeyboardIcons(int outlinedRes, int filledRes) {
        this.outlinedRes = outlinedRes;
        this.filledRes = filledRes;
    }

    public int res(boolean filled) {
        return filled ? filledRes : outlinedRes;
    }

    public int res(String style) {
        return res(IconStyle.isFilled(style));
    }
}
