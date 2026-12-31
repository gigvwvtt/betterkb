package ru.betterkb.mobile.ui;

import static ru.betterkb.mobile.ui.DialogChrome.*;
import static ru.betterkb.mobile.ui.SystemClipboard.*;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.KeyboardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Legacy clipboard dialog. The keyboard now uses the in-place clipboard panel; kept for API compatibility. */
final class ClipboardDialog {
    private ClipboardDialog() {}

    public static void showClipboard(Context c, KeyboardView kv) {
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
        title.setText(R.string.clipboard_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        boolean pro = e.flag("flag_clipboard_pro");
        if (pro) {
            TextView hint = new TextView(c);
            hint.setText(R.string.clipboard_swipe_hint);
            hint.setTextColor(fg & 0xAAFFFFFF);
            hint.setTextSize(11.5f);
            hint.setPadding(0, (int) dp(c, 2), 0, (int) dp(c, 4));
            root.addView(hint);
        }

        ScrollView sv = new ScrollView(c);
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        root.addView(sv);

        if (!pro) {
            List<String> entries = new ArrayList<>(e.clipboard());
            if (entries.isEmpty()) {
                TextView empty = new TextView(c);
                empty.setText(R.string.clipboard_empty);
                empty.setTextColor(fg & 0xAAFFFFFF);
                empty.setPadding(0, (int) dp(c, 8), 0, (int) dp(c, 8));
                list.addView(empty);
            }
            for (String entry : entries) {
                String single = entry.replace('\n', ' ');
                if (single.length() > 80) single = single.substring(0, 80) + "…";
                TextView row = button(c, single, t.buttonBg, readable(t.buttonBg, fg));
                row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                row.setOnClickListener(v -> {
                    kv.insertText(entry);
                    dialog.dismiss();
                });
                row.setOnLongClickListener(v -> {
                    e.clipboardDelete(entry);
                    toast(c, c.getString(R.string.clipboard_deleted));
                    dialog.dismiss();
                    showClipboard(c, kv);
                    return true;
                });
                list.addView(row, wrapParams(c, 4));
            }
        } else {
            List<Engine.ClipboardEntry> entries = new ArrayList<>(e.clipboardEntries());
            if (entries.isEmpty()) {
                TextView empty = new TextView(c);
                empty.setText(R.string.clipboard_empty);
                empty.setTextColor(fg & 0xAAFFFFFF);
                empty.setPadding(0, (int) dp(c, 8), 0, (int) dp(c, 8));
                list.addView(empty);
            }
            SimpleDateFormat fmt = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
            final float swipeThreshold = dp(c, 80);
            final float tapSlop = dp(c, 10);
            for (Engine.ClipboardEntry entry : entries) {
                String single = entry.text.replace('\n', ' ');
                if (single.length() > 80) single = single.substring(0, 80) + "…";
                StringBuilder label = new StringBuilder();
                if (entry.pinned) {
                    label.append(c.getString(R.string.clipboard_pinned_marker)).append(' ');
                }
                label.append(single);
                label.append("\n").append(fmt.format(new Date(entry.time)));
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView body = button(c, label.toString(), t.buttonBg, readable(t.buttonBg, fg));
                body.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                final float[] downX = {0f};
                final float[] downY = {0f};
                body.setOnTouchListener((v, ev) -> {
                    switch (ev.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            downX[0] = ev.getRawX();
                            downY[0] = ev.getRawY();
                            row.setTranslationX(0f);
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            float dx = ev.getRawX() - downX[0];
                            if (dx < 0f) row.setTranslationX(dx);
                            return true;
                        case MotionEvent.ACTION_UP:
                            float upDx = ev.getRawX() - downX[0];
                            float upDy = ev.getRawY() - downY[0];
                            if (upDx <= -swipeThreshold) {
                                e.clipboardDelete(entry.text);
                                toast(c, c.getString(R.string.clipboard_deleted));
                                dialog.dismiss();
                                showClipboard(c, kv);
                            } else if (Math.abs(upDx) < tapSlop && Math.abs(upDy) < tapSlop) {
                                kv.insertText(entry.text);
                                dialog.dismiss();
                            } else {
                                row.setTranslationX(0f);
                            }
                            return true;
                        case MotionEvent.ACTION_CANCEL:
                            row.setTranslationX(0f);
                            return true;
                    }
                    return false;
                });
                LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                row.addView(body, bodyLp);
                int pinBg = entry.pinned ? ac : t.buttonBg;
                TextView pin = button(c, c.getString(entry.pinned
                                ? R.string.clipboard_unpin : R.string.clipboard_pin),
                        pinBg, readable(pinBg, entry.pinned ? 0xFFFFFFFF : fg));
                pin.setOnClickListener(v -> {
                    e.setClipboardPinned(entry.text, !entry.pinned);
                    dialog.dismiss();
                    showClipboard(c, kv);
                });
                LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pinLp.leftMargin = (int) dp(c, 4);
                row.addView(pin, pinLp);
                list.addView(row, wrapParams(c, 4));
            }
        }
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView pasteSys = button(c, c.getString(R.string.clipboard_paste_system), ac,
                readable(ac, 0xFFFFFFFF));
        pasteSys.setOnClickListener(v -> {
            String text = systemClipboardText(c);
            if (!text.isEmpty()) {
                kv.insertText(text);
                kv.rememberClip(text);
            }
            dialog.dismiss();
        });
        row.addView(pasteSys, wrapParams(c, 8));
        TextView clear = button(c, c.getString(R.string.clipboard_clear), t.buttonBg,
                readable(t.buttonBg, fg));
        clear.setOnClickListener(v -> {
            e.clipboardClear();
            dialog.dismiss();
        });
        row.addView(clear, wrapParams(c, 8));
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        row.addView(close, wrapParams(c, 8));
        root.addView(row);
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }
}
