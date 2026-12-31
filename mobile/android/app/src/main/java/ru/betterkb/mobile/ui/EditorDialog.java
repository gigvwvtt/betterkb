package ru.betterkb.mobile.ui;

import static ru.betterkb.mobile.ui.DialogChrome.*;
import static ru.betterkb.mobile.ui.SystemClipboard.*;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.KeyboardView;

/** Editor action grid with cursor, clipboard and selection commands. */
final class EditorDialog {
    private EditorDialog() {}

    public static void showEditor(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        Dialog dialog = new Dialog(c);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 14), (int) dp(c, 12), (int) dp(c, 14), (int) dp(c, 12));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);
        TextView title = new TextView(c);
        title.setText(R.string.editor_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        String[][] actions = {
                {c.getString(R.string.editor_undo), "undo"},
                {c.getString(R.string.editor_redo), "redo"},
                {c.getString(R.string.editor_cut), "cut"},
                {c.getString(R.string.editor_copy), "copy"},
                {c.getString(R.string.editor_paste), "paste"},
                {c.getString(R.string.editor_select_all), "selectall"},
                {"◀", "left"}, {"▶", "right"}, {"⏮", "wordleft"}, {"⏭", "wordright"},
                {"|◀", "home"}, {"▶|", "end"}
        };
        for (int i = 0; i < actions.length; i += 3) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 3, actions.length); j++) {
                final String action = actions[j][1];
                TextView b = button(c, actions[j][0], t.buttonBg, readable(t.buttonBg, fg));
                b.setOnClickListener(v -> runEditorAction(c, kv, action));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.topMargin = (int) dp(c, 5);
                lp.rightMargin = (int) dp(c, 5);
                row.addView(b, lp);
            }
            grid.addView(row);
        }
        root.addView(grid);
        TextView close = button(c, c.getString(R.string.dialog_close), ac,
                readable(ac, 0xFFFFFFFF));
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close, wrapParams(c, 10));
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    private static void runEditorAction(Context c, KeyboardView kv, String action) {
        Engine e = kv.engine();
        if (e == null) return;
        switch (action) {
            case "undo": e.undo(); break;
            case "redo": e.redo(); break;
            case "copy":
                if (e.copy()) setSystemClipboard(c, e.systemClipboard());
                break;
            case "cut":
                if (e.cut()) setSystemClipboard(c, e.systemClipboard());
                if (c instanceof android.app.Activity) {
                    kv.rememberClip(e.systemClipboard());
                }
                break;
            case "paste": {
                String clip = systemClipboardText(c);
                if (!clip.isEmpty()) {
                    e.setClipboardText(clip);
                    e.paste();
                }
                break;
            }
            case "selectall": e.selectAll(); break;
            default:
                if (e.cursor(action)) kv.hapticCursorTick();
                break;
        }
        kv.syncFromEngine();
    }
}
