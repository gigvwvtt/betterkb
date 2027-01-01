package ru.betterkb.mobile.settings.variant;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugLogShare;
import ru.betterkb.mobile.logging.DebugLogSharePolicy;
import ru.betterkb.mobile.logging.DebugMetrics;

/** Native Muse+ log share sheet backed by the existing debug share policy. */
public final class VariantBShareSheet {
    private static final String TAG = "betterkb.variantb";

    private VariantBShareSheet() {
    }

    public static void show(Activity activity, Engine engine) {
        if (activity == null) return;
        if (!DebugLogShare.isAvailable()) return;
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("variant.b.share.open");
            DebugLog.i(TAG, "ev=variant.b.share.open");
        }
        Context context = activity;
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        LinearLayout content = VariantBUIKit.column(context);
        content.setPadding(VariantBUIKit.dp(context, 20f), VariantBUIKit.dp(context, 8f),
                VariantBUIKit.dp(context, 20f), VariantBUIKit.dp(context, 24f));
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(VariantBUIKit.CARD);
        float corner = VariantBUIKit.dp(context, 28f);
        sheetBg.setCornerRadii(new float[]{corner, corner, corner, corner, 0f, 0f, 0f, 0f});
        content.setBackground(sheetBg);

        View handle = new View(context);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(
                VariantBUIKit.dp(context, 38f), VariantBUIKit.dp(context, 5f));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.bottomMargin = VariantBUIKit.dp(context, 16f);
        handle.setLayoutParams(handleLp);
        handle.setBackground(VariantBUIKit.rounded(0xFFD8CFC0, 999f, context));
        content.addView(handle);

        TextView title = VariantBUIKit.heading(context,
                context.getString(R.string.variant_b_share_title), 24f, VariantBUIKit.INK);
        content.addView(title);

        TextView intro = VariantBUIKit.body(context,
                context.getString(R.string.variant_b_share_intro), 14f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.topMargin = VariantBUIKit.dp(context, 8f);
        introLp.bottomMargin = VariantBUIKit.dp(context, 14f);
        content.addView(intro, introLp);

        final DebugLogSharePolicy.State[] current = {DebugLogSharePolicy.defaults()};
        final boolean[] applying = {false};

        MaterialCardView redactCard = VariantBUIKit.card(context, VariantBUIKit.CARD_SOFT,
                VariantBUIKit.LINE, 18f);
        LinearLayout redactRow = shareToggleRow(context, redactCard,
                context.getString(R.string.variant_b_share_redact_title),
                context.getString(R.string.variant_b_share_redact_sub));
        final MaterialSwitch redactSwitch = (MaterialSwitch) redactRow.getTag();
        content.addView(redactCard);

        MaterialCardView encryptCard = VariantBUIKit.card(context, VariantBUIKit.CARD_SOFT,
                VariantBUIKit.LINE, 18f);
        LinearLayout encryptRow = shareToggleRow(context, encryptCard,
                context.getString(R.string.variant_b_share_encrypt_title),
                context.getString(R.string.variant_b_share_encrypt_sub));
        final MaterialSwitch encryptSwitch = (MaterialSwitch) encryptRow.getTag();
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = VariantBUIKit.dp(context, 10f);
        content.addView(encryptCard, cardLp);

        final EditText passphrase = new EditText(context);
        passphrase.setHint(R.string.variant_b_share_pass_hint);
        passphrase.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passphrase.setSingleLine(true);
        passphrase.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        passphrase.setTypeface(VariantBUIKit.medium(context));
        passphrase.setTextColor(VariantBUIKit.INK);
        passphrase.setHintTextColor(VariantBUIKit.TEXT_FAINT);
        passphrase.setBackground(VariantBUIKit.roundedStroke(VariantBUIKit.CARD,
                VariantBUIKit.LINE, 1f, 16f, context));
        passphrase.setPadding(VariantBUIKit.dp(context, 16f), VariantBUIKit.dp(context, 14f),
                VariantBUIKit.dp(context, 16f), VariantBUIKit.dp(context, 14f));
        passphrase.setMinimumHeight(VariantBUIKit.dp(context, 52f));
        LinearLayout.LayoutParams passLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        passLp.topMargin = VariantBUIKit.dp(context, 10f);
        content.addView(passphrase, passLp);

        final TextView summary = VariantBUIKit.text(context, "", 13f,
                VariantBUIKit.TEAL, VariantBUIKit.bold(context));
        summary.setPadding(VariantBUIKit.dp(context, 13f), VariantBUIKit.dp(context, 11f),
                VariantBUIKit.dp(context, 13f), VariantBUIKit.dp(context, 11f));
        LinearLayout.LayoutParams summaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        summaryLp.topMargin = VariantBUIKit.dp(context, 12f);
        content.addView(summary, summaryLp);

        final Runnable[] applyState = new Runnable[1];
        applyState[0] = () -> {
            applying[0] = true;
            redactSwitch.setChecked(current[0].redact);
            encryptSwitch.setChecked(current[0].encrypt);
            passphrase.setEnabled(current[0].encrypt);
            passphrase.setAlpha(current[0].encrypt ? 1f : 0.45f);
            if (current[0].redact && current[0].encrypt) {
                summary.setText(R.string.variant_b_share_summary_safe);
                summary.setTextColor(VariantBUIKit.TEAL);
                summary.setBackground(VariantBUIKit.rounded(VariantBUIKit.TEAL_SOFT, 14f, context));
            } else if (!current[0].redact && !current[0].encrypt) {
                summary.setText(R.string.variant_b_share_summary_risk);
                summary.setTextColor(VariantBUIKit.WARN);
                summary.setBackground(VariantBUIKit.rounded(VariantBUIKit.WARN_SOFT, 14f, context));
            } else if (!current[0].encrypt) {
                summary.setText(R.string.variant_b_share_summary_no_encrypt);
                summary.setTextColor(VariantBUIKit.WARN);
                summary.setBackground(VariantBUIKit.rounded(VariantBUIKit.WARN_SOFT, 14f, context));
            } else {
                summary.setText(R.string.variant_b_share_summary_no_redact);
                summary.setTextColor(VariantBUIKit.WARN);
                summary.setBackground(VariantBUIKit.rounded(VariantBUIKit.WARN_SOFT, 14f, context));
            }
            applying[0] = false;
        };
        applyState[0].run();

        android.widget.CompoundButton.OnCheckedChangeListener listener = (button, checked) -> {
            if (applying[0]) return;
            DebugLogSharePolicy.Transition transition = DebugLogSharePolicy.requestChange(
                    current[0], redactSwitch.isChecked(), encryptSwitch.isChecked());
            if (!transition.needsConfirmation) {
                current[0] = transition.state;
                applyState[0].run();
                return;
            }
            logWarning(transition.warning, "show");
            showWarning(activity, transition.warning,
                    () -> {
                        current[0] = DebugLogSharePolicy.confirm(transition.proposed);
                        applyState[0].run();
                        logWarning(transition.warning, "confirm");
                    },
                    () -> {
                        current[0] = DebugLogSharePolicy.cancel(current[0]);
                        applyState[0].run();
                        logWarning(transition.warning, "cancel");
                    });
        };
        redactSwitch.setOnCheckedChangeListener(listener);
        encryptSwitch.setOnCheckedChangeListener(listener);

        LinearLayout buttons = VariantBUIKit.row(context);
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsLp.topMargin = VariantBUIKit.dp(context, 18f);
        com.google.android.material.button.MaterialButton cancel =
                VariantBUIKit.button(context, context.getString(R.string.variant_b_share_cancel),
                        VariantBUIKit.CARD, VariantBUIKit.INK, VariantBUIKit.LINE_STRONG);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0,
                VariantBUIKit.dp(context, 52f), 0.85f);
        cancelLp.rightMargin = VariantBUIKit.dp(context, 10f);
        cancel.setLayoutParams(cancelLp);
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel);

        com.google.android.material.button.MaterialButton send =
                VariantBUIKit.button(context, context.getString(R.string.variant_b_share_send),
                        VariantBUIKit.CORAL, VariantBUIKit.WHITE, 0);
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(0,
                VariantBUIKit.dp(context, 52f), 1.35f);
        send.setLayoutParams(sendLp);
        send.setOnClickListener(v -> {
            final boolean doRedact = redactSwitch.isChecked();
            final boolean doEncrypt = encryptSwitch.isChecked();
            final String password = passphrase.getText() == null
                    ? "" : passphrase.getText().toString();
            if (doEncrypt && password.trim().isEmpty()) {
                Toast.makeText(context, R.string.variant_b_share_missing_pass,
                        Toast.LENGTH_LONG).show();
                return;
            }
            final char[] chars = doEncrypt ? password.toCharArray() : null;
            if (passphrase.getText() != null) passphrase.getText().clear();
            dialog.dismiss();
            Toast.makeText(context, R.string.variant_b_share_preparing, Toast.LENGTH_SHORT).show();
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("variant.b.share.send");
                DebugLog.i(TAG, "ev=variant.b.share.send redact=" + doRedact
                        + " encrypt=" + doEncrypt);
            }
            final Context appContext = activity.getApplicationContext();
            final String coreMetrics = engine == null ? "" : engine.metricsSnapshot();
            new Thread(() -> {
                DebugLogShare.Result result = null;
                try {
                    result = DebugLogShare.prepare(appContext, coreMetrics, doRedact,
                            doEncrypt, chars);
                } finally {
                    if (chars != null) Arrays.fill(chars, '\0');
                }
                final DebugLogShare.Result prepared = result;
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    if (prepared == null || !prepared.ok) {
                        String reason = prepared == null ? "prepare_failed" : prepared.error;
                        if (DebugLog.isEnabled()) {
                            DebugMetrics.increment("variant.b.share.error");
                            DebugLog.w(TAG, "ev=variant.b.share.error reason=" + reason);
                        }
                        Toast.makeText(activity, activity.getString(
                                R.string.variant_b_share_failed, reason), Toast.LENGTH_LONG).show();
                        return;
                    }
                    DebugLogShare.LaunchResult launched = DebugLogShare.launch(activity, prepared);
                    if (!launched.ok) {
                        if (DebugLog.isEnabled()) {
                            DebugMetrics.increment("variant.b.share.launch_error");
                            DebugLog.w(TAG, "ev=variant.b.share.launch_error reason="
                                    + launched.error);
                        }
                        Toast.makeText(activity, activity.getString(
                                R.string.variant_b_share_launch_failed, launched.error),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }, "betterkb-log-share").start();
        });
        buttons.addView(send);
        content.addView(buttons, buttonsLp);

        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.addView(content);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private static LinearLayout shareToggleRow(Context context, MaterialCardView card,
            String titleText, String subText) {
        LinearLayout row = VariantBUIKit.row(context);
        row.setPadding(VariantBUIKit.dp(context, 16f), VariantBUIKit.dp(context, 12f),
                VariantBUIKit.dp(context, 12f), VariantBUIKit.dp(context, 12f));
        LinearLayout texts = VariantBUIKit.column(context);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(VariantBUIKit.heading(context, titleText, 16f, VariantBUIKit.INK));
        TextView sub = VariantBUIKit.body(context, subText, 12.5f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = VariantBUIKit.dp(context, 3f);
        texts.addView(sub, subLp);
        row.addView(texts);
        MaterialSwitch sw = VariantBUIKit.switchView(context);
        sw.setContentDescription(titleText);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = VariantBUIKit.dp(context, 8f);
        row.addView(sw, swLp);
        row.setTag(sw);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private interface Callback {
        void run();
    }

    private static void showWarning(Activity activity, DebugLogSharePolicy.Warning warning,
            Callback onConfirm, Callback onCancel) {
        int bodyRes;
        int confirmRes;
        List<Integer> lines = new ArrayList<>();
        switch (warning) {
            case UNREDACTED:
                bodyRes = R.string.variant_b_warn_unredacted;
                confirmRes = R.string.variant_b_warn_confirm_unredacted;
                lines.add(R.string.variant_b_warn_unredacted_short);
                break;
            case UNENCRYPTED:
                bodyRes = R.string.variant_b_warn_unencrypted;
                confirmRes = R.string.variant_b_warn_confirm_unencrypted;
                lines.add(R.string.variant_b_warn_unencrypted_short);
                break;
            case UNENCRYPTED_AND_UNREDACTED:
                bodyRes = R.string.variant_b_warn_both;
                confirmRes = R.string.variant_b_warn_confirm_both;
                lines.add(R.string.variant_b_warn_unencrypted_short);
                lines.add(R.string.variant_b_warn_unredacted_short);
                lines.add(R.string.variant_b_warn_both_short);
                break;
            default:
                return;
        }
        Context context = activity;
        LinearLayout wrapper = VariantBUIKit.column(context);
        wrapper.setPadding(VariantBUIKit.dp(context, 18f), VariantBUIKit.dp(context, 18f),
                VariantBUIKit.dp(context, 18f), VariantBUIKit.dp(context, 18f));

        LinearLayout card = VariantBUIKit.column(context);
        card.setPadding(VariantBUIKit.dp(context, 22f), VariantBUIKit.dp(context, 22f),
                VariantBUIKit.dp(context, 22f), VariantBUIKit.dp(context, 22f));
        card.setBackground(VariantBUIKit.roundedStroke(0xFFFFF8F7,
                VariantBUIKit.WARN, 2f, 24f, context));

        TextView kicker = VariantBUIKit.label(context, "ВНИМАНИЕ · ПРИВАТНОСТЬ", 11.5f,
                VariantBUIKit.WARN);
        kicker.setLetterSpacing(0.12f);
        card.addView(kicker);

        TextView title = VariantBUIKit.heading(context,
                context.getString(R.string.variant_b_warn_title), 36f, VariantBUIKit.WARN);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = VariantBUIKit.dp(context, 4f);
        card.addView(title, titleLp);

        TextView body = VariantBUIKit.text(context, context.getString(bodyRes), 18f,
                VariantBUIKit.WARN, VariantBUIKit.bold(context));
        body.setLineSpacing(0f, 1.16f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = VariantBUIKit.dp(context, 10f);
        card.addView(body, bodyLp);

        for (int res : lines) {
            TextView line = VariantBUIKit.text(context, "•  " + context.getString(res), 13.5f,
                    VariantBUIKit.WARN, VariantBUIKit.semibold(context));
            line.setPadding(VariantBUIKit.dp(context, 13f), VariantBUIKit.dp(context, 9f),
                    VariantBUIKit.dp(context, 13f), VariantBUIKit.dp(context, 9f));
            line.setBackground(VariantBUIKit.rounded(0xFFFBE2DF, 14f, context));
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lineLp.topMargin = VariantBUIKit.dp(context, 7f);
            card.addView(line, lineLp);
        }

        final boolean[] resolved = {false};
        com.google.android.material.button.MaterialButton cancel =
                VariantBUIKit.button(context, context.getString(R.string.variant_b_warn_back),
                        0xFFFFF8F7, VariantBUIKit.WARN, VariantBUIKit.WARN);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantBUIKit.dp(context, 52f));
        cancelLp.topMargin = VariantBUIKit.dp(context, 18f);
        card.addView(cancel, cancelLp);

        com.google.android.material.button.MaterialButton confirm =
                VariantBUIKit.button(context, context.getString(confirmRes),
                        VariantBUIKit.WARN, VariantBUIKit.WHITE, 0);
        LinearLayout.LayoutParams confirmLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantBUIKit.dp(context, 52f));
        confirmLp.topMargin = VariantBUIKit.dp(context, 10f);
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
            onCancel.run();
        });
        confirm.setOnClickListener(v -> {
            if (resolved[0]) return;
            resolved[0] = true;
            dialog.dismiss();
            onConfirm.run();
        });
        dialog.setOnCancelListener(d -> {
            if (resolved[0]) return;
            resolved[0] = true;
            onCancel.run();
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private static void logWarning(DebugLogSharePolicy.Warning warning, String result) {
        if (!DebugLog.isEnabled()) return;
        String kind;
        switch (warning) {
            case UNENCRYPTED:
                kind = "unencrypted";
                break;
            case UNREDACTED:
                kind = "unredacted";
                break;
            case UNENCRYPTED_AND_UNREDACTED:
                kind = "both";
                break;
            default:
                return;
        }
        DebugMetrics.increment("variant.b.share.warning." + result);
        DebugLog.i(TAG, "ev=variant.b.share.warning kind=" + kind + " result=" + result);
    }
}
