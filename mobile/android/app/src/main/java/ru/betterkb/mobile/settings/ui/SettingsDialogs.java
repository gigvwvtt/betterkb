package ru.betterkb.mobile.settings.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Shared styled confirmation dialog for settings actions. */
public final class SettingsDialogs {
    private SettingsDialogs() {
    }

    public static void showConfirm(Context context, SettingsUiKit ui, SettingsPalette palette,
            String title, String message, String positive, boolean danger, Runnable onConfirm) {
        if (context == null || ui == null || palette == null) return;
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            if (activity.isFinishing() || activity.isDestroyed()) return;
        }
        final AlertDialog[] dialogRef = new AlertDialog[1];
        LinearLayout wrapper = ui.column();
        wrapper.setPadding(ui.dp(20f), ui.dp(20f), ui.dp(20f), ui.dp(20f));
        LinearLayout card = ui.column();
        card.setPadding(ui.dp(20f), ui.dp(20f), ui.dp(20f), ui.dp(20f));
        card.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 24f));
        card.addView(ui.heading(title, 19f, palette.ink));
        TextView body = ui.body(message, 13.5f, palette.muted);
        body.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = ui.dp(8f);
        card.addView(body, bodyLp);
        LinearLayout buttons = ui.row();
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsLp.topMargin = ui.dp(16f);
        MaterialButton cancel = ui.button(context.getString(R.string.variant_final_confirm_cancel),
                SettingsUiKit.BUTTON_OUTLINED);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, ui.dp(48f), 1f);
        cancelLp.rightMargin = ui.dp(8f);
        cancel.setOnClickListener(v -> {
            if (dialogRef[0] != null) dialogRef[0].dismiss();
        });
        buttons.addView(cancel, cancelLp);
        MaterialButton ok = ui.button(positive, danger ? SettingsUiKit.BUTTON_DANGER
                : SettingsUiKit.BUTTON_PRIMARY);
        ok.setOnClickListener(v -> {
            if (dialogRef[0] != null) dialogRef[0].dismiss();
            onConfirm.run();
        });
        buttons.addView(ok, new LinearLayout.LayoutParams(0, ui.dp(48f), 1f));
        card.addView(buttons, buttonsLp);
        wrapper.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new MaterialAlertDialogBuilder(context).setView(wrapper).create();
        dialogRef[0] = dialog;
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
}
