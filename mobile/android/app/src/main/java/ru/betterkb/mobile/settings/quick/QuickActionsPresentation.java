package ru.betterkb.mobile.settings.quick;

import ru.betterkb.mobile.R;

/** Stable resource mapping for quick action ids. */
final class QuickActionsPresentation {
    private QuickActionsPresentation() {
    }

    static int labelRes(String action) {
        switch (action) {
            case "clipboard": return R.string.variant_final_quick_clipboard;
            case "editor": return R.string.variant_final_quick_editor;
            case "launcher": return R.string.variant_final_quick_launcher;
            case "themes": return R.string.variant_final_quick_themes;
            case "snippets": return R.string.variant_final_quick_snippets;
            case "settings":
            default: return R.string.variant_final_quick_settings;
        }
    }

    static int subRes(String action) {
        switch (action) {
            case "clipboard": return R.string.variant_final_quick_clipboard_sub;
            case "editor": return R.string.variant_final_quick_editor_sub;
            case "launcher": return R.string.variant_final_quick_launcher_sub;
            case "themes": return R.string.variant_final_quick_themes_sub;
            case "snippets": return R.string.variant_final_quick_snippets_sub;
            case "settings":
            default: return R.string.variant_final_quick_settings_sub;
        }
    }

    static int iconRes(String action) {
        switch (action) {
            case "clipboard": return R.drawable.variant_final_ic_clipboard;
            case "editor": return R.drawable.variant_final_ic_editor;
            case "launcher": return R.drawable.variant_final_ic_launcher;
            case "themes": return R.drawable.variant_final_ic_themes;
            case "snippets": return R.drawable.variant_final_ic_clipboard;
            case "settings":
            default: return R.drawable.variant_final_ic_settings;
        }
    }
}
