package ru.betterkb.mobile.ui;

import static ru.betterkb.mobile.ui.DialogChrome.*;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.KeyboardView;

import java.util.ArrayList;
import java.util.List;

/** Scrollable candidate popover with remove, block and undo actions. */
final class CandidatePopoverDialog {
    private CandidatePopoverDialog() {}

    public static void showCandidatePopover(Context c, KeyboardView kv, String pressedWord) {
        if (c == null || kv == null) return;
        final Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        final Engine.Theme t = e.theme();
        final int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        final String selected = pressedWord == null ? "" : pressedWord;
        final Dialog dialog = new Dialog(c);
        final LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 14), (int) dp(c, 12), (int) dp(c, 14), (int) dp(c, 12));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);

        TextView title = new TextView(c);
        title.setText(R.string.candidate_popover_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        final TextView status = new TextView(c);
        status.setTextColor(fg & 0xCCFFFFFF);
        status.setTextSize(12.5f);
        status.setPadding(0, (int) dp(c, 6), 0, (int) dp(c, 4));
        status.setVisibility(View.GONE);
        root.addView(status);

        final ScrollView scroll = new ScrollView(c);
        final LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(c, 260)));

        final LinearLayout footer = new LinearLayout(c);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        final TextView undo = button(c, c.getString(R.string.candidate_popover_undo), ac,
                readable(ac, 0xFFFFFFFF));
        undo.setVisibility(View.GONE);
        footer.addView(undo, wrapParams(c, 8));
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        footer.addView(close, wrapParams(c, 8));
        root.addView(footer);

        final String[] undoKind = {null};
        final String[] undoWord = {null};
        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            list.removeAllViews();
            List<String> words = new ArrayList<>(e.candidates());
            if (words.isEmpty()) {
                TextView empty = new TextView(c);
                empty.setText(R.string.candidate_popover_empty);
                empty.setTextColor(fg & 0xAAFFFFFF);
                empty.setTextSize(13f);
                empty.setPadding(0, (int) dp(c, 8), 0, (int) dp(c, 8));
                list.addView(empty);
            }
            for (String word : words) {
                if (word == null || word.isEmpty()) continue;
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                boolean highlighted = word.equals(selected);
                int rowBg = highlighted ? ac : t.buttonBg;
                int rowFg = readable(rowBg, highlighted ? 0xFFFFFFFF : fg);
                TextView choice = button(c, word, rowBg, rowFg);
                choice.setTextSize(15f);
                choice.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                choice.setOnClickListener(v -> {
                    if (kv.chooseCandidateText(word)) {
                        dialog.dismiss();
                    } else {
                        setPopoverStatus(status, c.getString(
                                R.string.candidate_popover_choose_failed, word));
                        rebuild[0].run();
                    }
                });
                row.addView(choice, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView remove = button(c, c.getString(R.string.candidate_popover_remove),
                        t.buttonBg, readable(t.buttonBg, fg));
                remove.setTextSize(11f);
                remove.setOnClickListener(v -> {
                    if (e.removeWord(word)) {
                        undoKind[0] = "remove";
                        undoWord[0] = word;
                        rebuild[0].run();
                        String msg = c.getString(R.string.candidate_popover_removed, word);
                        setPopoverStatus(status, msg);
                        toast(c, msg);
                    } else {
                        setPopoverStatus(status, c.getString(
                                R.string.candidate_popover_not_removable, word));
                    }
                    syncKeyboard(kv);
                });
                LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                actionLp.leftMargin = (int) dp(c, 4);
                row.addView(remove, actionLp);

                TextView block = button(c, c.getString(R.string.candidate_popover_block),
                        t.buttonBg, readable(t.buttonBg, fg));
                block.setTextSize(11f);
                block.setOnClickListener(v -> {
                    if (e.blockWord(word)) {
                        undoKind[0] = "block";
                        undoWord[0] = word;
                        rebuild[0].run();
                        String msg = c.getString(R.string.candidate_popover_blocked, word);
                        setPopoverStatus(status, msg);
                        toast(c, msg);
                    } else {
                        setPopoverStatus(status, c.getString(
                                R.string.candidate_popover_block_failed, word));
                    }
                    syncKeyboard(kv);
                });
                LinearLayout.LayoutParams blockLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blockLp.leftMargin = (int) dp(c, 4);
                row.addView(block, blockLp);

                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.topMargin = (int) dp(c, 4);
                list.addView(row, rowLp);
            }
            boolean hasUndo = undoKind[0] != null && undoWord[0] != null;
            undo.setVisibility(hasUndo ? View.VISIBLE : View.GONE);
        };

        undo.setOnClickListener(v -> {
            String kind = undoKind[0];
            String word = undoWord[0];
            if (kind == null || word == null) return;
            boolean ok = "remove".equals(kind) ? e.addWord(word) : e.unblockWord(word);
            undoKind[0] = null;
            undoWord[0] = null;
            rebuild[0].run();
            String msg = c.getString(ok ? R.string.candidate_popover_restored
                    : R.string.candidate_popover_restore_failed, word);
            setPopoverStatus(status, msg);
            toast(c, msg);
            syncKeyboard(kv);
        });

        rebuild[0].run();
        dialog.setContentView(root);
        styleDialog(dialog, t);
        kv.attachPopover(dialog);
        showDialog(dialog, c, kv);
        if (!dialog.isShowing()) kv.attachPopover(null);
    }

    private static void setPopoverStatus(TextView status, String message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }

    private static void syncKeyboard(KeyboardView kv) {
        if (kv != null && kv.isReady()) kv.syncFromEngine();
    }
}
