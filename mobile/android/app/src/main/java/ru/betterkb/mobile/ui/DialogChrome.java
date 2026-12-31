package ru.betterkb.mobile.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Shared colors, sizing, buttons and window attachment for keyboard dialogs. */
final class DialogChrome {
    private DialogChrome() {}

    static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    static boolean darkSurface(Engine.Theme t) {
        return ThemeRoles.isDarkSurface(t.bg1, t.dark, t.companionIsDark);
    }

    static int bgColor(Engine.Theme t) {
        return ThemeRoles.surfaceColor(t.bg1, t.bg2, darkSurface(t));
    }

    static int fgColor(Engine.Theme t) {
        int bg = bgColor(t);
        int preferred = (t.keyFg >>> 24) != 0
                ? t.keyFg : (darkSurface(t) ? 0xFFEDE7F6 : 0xFF1C1B1F);
        return readable(bg, preferred);
    }

    static int accent(Engine.Theme t) {
        int bg = bgColor(t);
        return ThemeRoles.accentColor(t.actionBg, bg, t.keyFg, darkSurface(t));
    }

    static int buttonBg(Engine.Theme t) {
        int bg = bgColor(t);
        return ThemeRoles.buttonColor(t.buttonBg, bg, t.keyFg, darkSurface(t));
    }

    static int buttonFg(Engine.Theme t) {
        return readable(buttonBg(t), fgColor(t));
    }

    static int readable(int bg, int preferred) {
        return ThemeRoles.readable(bg, preferred);
    }

    static TextView button(Context c, String label, int bg, int fg) {
        TextView v = new TextView(c);
        v.setText(label);
        v.setTextColor(fg);
        v.setTextSize(13.5f);
        v.setGravity(Gravity.CENTER);
        v.setPadding((int) dp(c, 12), (int) dp(c, 8), (int) dp(c, 12), (int) dp(c, 8));
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(c, 10));
        v.setBackground(d);
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    static LinearLayout.LayoutParams wrapParams(Context c, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) dp(c, margin);
        lp.rightMargin = (int) dp(c, margin);
        return lp;
    }

    static void styleDialog(Dialog d, Engine.Theme t) {
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }
    }

    static void showDialog(Dialog dialog, Context c, KeyboardView kv) {
        Window w = dialog.getWindow();
        if (w != null && kv != null && !(c instanceof Activity)) {
            android.os.IBinder token = kv.getWindowToken();
            if (token == null) {
                dialog.dismiss();
                return;
            }
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.token = token;
            lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
            // Keep focus in the client editor so the IME window stays visible;
            // an attached dialog becomes invisible with its parent when MIUI
            // hides the IME after focus moves to the dialog. Dialogs with their
            // own text field (theme search) still need input focus.
            if (!containsEditText(w.getDecorView())) {
                lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            }
            w.setAttributes(lp);
        }
        try {
            dialog.show();
        } catch (RuntimeException ignored) {
        }
    }

    static boolean containsEditText(View view) {
        if (view instanceof EditText) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsEditText(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }
}
