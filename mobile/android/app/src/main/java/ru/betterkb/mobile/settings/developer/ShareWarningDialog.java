package ru.betterkb.mobile.settings.developer;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.logging.DebugLogSharePolicy;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Loud confirmation dialog before disabling redaction/encryption in log sharing. */
public final class ShareWarningDialog {
    private ShareWarningDialog() {
    }

    public static void show(Activity activity, SettingsUiKit ui, SettingsPalette p,
            DebugLogSharePolicy.Warning warning, Runnable onConfirm, Runnable onCancel) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            if (onCancel != null) onCancel.run();
            return;
        }
        int bodyRes;
        int confirmRes;
        List<Integer> lines = new ArrayList<>();
        switch (warning) {
            case UNREDACTED:
                bodyRes = R.string.variant_final_warn_unredacted;
                confirmRes = R.string.variant_final_warn_confirm_unredacted;
                lines.add(R.string.variant_final_warn_unredacted_short);
                break;
            case UNENCRYPTED:
                bodyRes = R.string.variant_final_warn_unencrypted;
                confirmRes = R.string.variant_final_warn_confirm_unencrypted;
                lines.add(R.string.variant_final_warn_unencrypted_short);
                break;
            case UNENCRYPTED_AND_UNREDACTED:
                bodyRes = R.string.variant_final_warn_both;
                confirmRes = R.string.variant_final_warn_confirm_both;
                lines.add(R.string.variant_final_warn_unencrypted_short);
                lines.add(R.string.variant_final_warn_unredacted_short);
                lines.add(R.string.variant_final_warn_both_short);
                break;
            default:
                return;
        }
        Context context = activity;
        int warnCard = SettingsPalette.readableColor(p.card, p.warn, p.ink, 4.5);
        LinearLayout wrapper = ui.column();
        wrapper.setPadding(ui.dp(18f), ui.dp(18f), ui.dp(18f), ui.dp(18f));
        LinearLayout card = ui.column();
        card.setPadding(ui.dp(22f), ui.dp(22f), ui.dp(22f), ui.dp(22f));
        card.setBackground(ui.roundedStroke(p.card, warnCard, 2f, 24f));

        card.addView(ui.label(context.getString(R.string.variant_final_warn_kicker), 11.5f,
                warnCard));
        card.addView(ui.heading(context.getString(R.string.variant_final_warn_title), 34f,
                warnCard));
        TextView body = ui.text(context.getString(bodyRes), 17f, warnCard, ui.bold());
        body.setLineSpacing(0f, 1.16f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = ui.dp(10f);
        card.addView(body, bodyLp);
        for (int res : lines) {
            TextView line = ui.text("•  " + context.getString(res), 13.5f, warnCard,
                    ui.semibold());
            line.setPadding(ui.dp(12f), ui.dp(9f), ui.dp(12f), ui.dp(9f));
            line.setBackground(ui.rounded(p.warnSoft, 14f));
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lineLp.topMargin = ui.dp(7f);
            card.addView(line, lineLp);
        }
        final boolean[] resolved = {false};
        MaterialButton cancel = ui.button(context.getString(R.string.variant_final_warn_back),
                SettingsUiKit.BUTTON_OUTLINED);
        cancel.setBackgroundTintList(android.content.res.ColorStateList.valueOf(p.card));
        cancel.setStrokeColor(android.content.res.ColorStateList.valueOf(warnCard));
        cancel.setTextColor(warnCard);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(50f));
        cancelLp.topMargin = ui.dp(18f);
        card.addView(cancel, cancelLp);
        MaterialButton confirm = ui.button(context.getString(confirmRes),
                SettingsUiKit.BUTTON_PRIMARY);
        confirm.setBackgroundTintList(android.content.res.ColorStateList.valueOf(warnCard));
        confirm.setTextColor(SettingsPalette.readableColor(
                warnCard, p.card, p.warn, 4.5));
        LinearLayout.LayoutParams confirmLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(50f));
        confirmLp.topMargin = ui.dp(10f);
        card.addView(confirm, confirmLp);
        wrapper.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setView(wrapper)
                .create();
        cancel.setOnClickListener(v -> {
            if (resolved[0]) return;
            resolved[0] = true;
            dialog.dismiss();
            if (onCancel != null) onCancel.run();
        });
        confirm.setOnClickListener(v -> {
            if (resolved[0]) return;
            resolved[0] = true;
            dialog.dismiss();
            if (onConfirm != null) onConfirm.run();
        });
        dialog.setOnCancelListener(d -> {
            if (resolved[0]) return;
            resolved[0] = true;
            if (onCancel != null) onCancel.run();
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
}
