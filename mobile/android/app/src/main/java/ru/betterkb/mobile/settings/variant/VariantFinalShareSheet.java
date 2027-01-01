package ru.betterkb.mobile.settings.variant;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugLogShare;
import ru.betterkb.mobile.logging.DebugLogSharePolicy;
import ru.betterkb.mobile.logging.DebugMetrics;

/** Native palette-aware log share sheet backed by the existing share policy. */
public final class VariantFinalShareSheet {
    private static final String TAG = "betterkb.final";

    private VariantFinalShareSheet() {
    }

    private static void trace(String event, String fields) {
        if (!DebugLog.isEnabled()) return;
        DebugMetrics.increment("variant.final." + event);
        String line = "ev=variant.final." + event;
        if (fields != null && !fields.isEmpty()) line += " " + fields;
        DebugLog.i(TAG, line);
    }

    public static BottomSheetDialog show(Activity activity, Engine engine,
            VariantFinalPalette palette) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || palette == null) return null;
        if (!DebugLogShare.isAvailable()) return null;
        trace("share.open", "");
        final Context context = activity;
        VariantFinalUIKit ui = new VariantFinalUIKit(context, palette);
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        LinearLayout content = ui.column();
        content.setPadding(ui.dp(20f), ui.dp(8f), ui.dp(20f), ui.dp(24f));
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(palette.card);
        float corner = ui.dp(28f);
        sheetBg.setCornerRadii(new float[]{corner, corner, corner, corner, 0f, 0f, 0f, 0f});
        content.setBackground(sheetBg);

        View handle = new View(context);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(
                ui.dp(38f), ui.dp(5f));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.bottomMargin = ui.dp(16f);
        handle.setLayoutParams(handleLp);
        handle.setBackground(ui.rounded(palette.lineStrong, 999f));
        content.addView(handle);

        content.addView(ui.heading(context.getString(R.string.variant_final_share_title), 24f,
                palette.ink));
        TextView intro = ui.body(context.getString(R.string.variant_final_share_intro), 14f,
                palette.muted);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.topMargin = ui.dp(6f);
        introLp.bottomMargin = ui.dp(14f);
        content.addView(intro, introLp);

        final DebugLogSharePolicy.State[] current = {DebugLogSharePolicy.defaults()};
        final boolean[] applying = {false};

        MaterialCardView optionsCard = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout options = ui.column();
        final ToggleRow redactRow = toggleRow(ui, context.getString(
                R.string.variant_final_share_redact_title),
                context.getString(R.string.variant_final_share_redact_sub), true);
        options.addView(redactRow.row);
        ui.addDivider(options, 16f);
        final ToggleRow encryptRow = toggleRow(ui, context.getString(
                R.string.variant_final_share_encrypt_title),
                context.getString(R.string.variant_final_share_encrypt_sub), true);
        options.addView(encryptRow.row);
        optionsCard.addView(options, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(optionsCard);

        final TextInputLayout passLayout = ui.input(
                context.getString(R.string.variant_final_share_pass_hint),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                EditorInfo.IME_ACTION_DONE, false);
        try {
            passLayout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
            passLayout.setEndIconTintList(android.content.res.ColorStateList.valueOf(
                    palette.muted));
        } catch (Throwable ignored) {
        }
        ui.applyInputPadding(passLayout, false, true);
        final EditText passphrase = passLayout.getEditText();
        LinearLayout.LayoutParams passLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        passLp.topMargin = ui.dp(12f);
        content.addView(passLayout, passLp);

        final TextView summary = ui.text("", 13f, palette.teal, ui.semibold());
        summary.setPadding(ui.dp(13f), ui.dp(11f), ui.dp(13f), ui.dp(11f));
        LinearLayout.LayoutParams summaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        summaryLp.topMargin = ui.dp(12f);
        content.addView(summary, summaryLp);

        final Runnable[] applyState = new Runnable[1];
        applyState[0] = () -> {
            applying[0] = true;
            redactRow.sw.setChecked(current[0].redact);
            encryptRow.sw.setChecked(current[0].encrypt);
            passLayout.setEnabled(current[0].encrypt);
            if (passphrase != null) passphrase.setEnabled(current[0].encrypt);
            passLayout.setAlpha(current[0].encrypt ? 1f : 0.5f);
            if (current[0].redact && current[0].encrypt) {
                summary.setText(R.string.variant_final_share_summary_safe);
                summary.setTextColor(palette.teal);
                summary.setBackground(ui.rounded(palette.tealSoft, 14f));
            } else if (!current[0].redact && !current[0].encrypt) {
                summary.setText(R.string.variant_final_share_summary_risk);
                summary.setTextColor(palette.warn);
                summary.setBackground(ui.rounded(palette.warnSoft, 14f));
            } else if (!current[0].encrypt) {
                summary.setText(R.string.variant_final_share_summary_no_encrypt);
                summary.setTextColor(palette.warn);
                summary.setBackground(ui.rounded(palette.warnSoft, 14f));
            } else {
                summary.setText(R.string.variant_final_share_summary_no_redact);
                summary.setTextColor(palette.warn);
                summary.setBackground(ui.rounded(palette.warnSoft, 14f));
            }
            applying[0] = false;
        };
        applyState[0].run();

        android.widget.CompoundButton.OnCheckedChangeListener listener = (button, checked) -> {
            if (applying[0]) return;
            DebugLogSharePolicy.Transition transition = DebugLogSharePolicy.requestChange(
                    current[0], redactRow.sw.isChecked(), encryptRow.sw.isChecked());
            if (!transition.needsConfirmation) {
                current[0] = transition.state;
                applyState[0].run();
                return;
            }
            logWarning(transition.warning, "show");
            try {
                showWarning(activity, ui, palette, transition.warning,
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
            } catch (Throwable t) {
                current[0] = DebugLogSharePolicy.cancel(current[0]);
                applyState[0].run();
                trace("share.warning_failed", "reason=exception");
                Toast.makeText(activity.getApplicationContext(),
                        context.getString(R.string.variant_final_share_open_failed),
                        Toast.LENGTH_SHORT).show();
            }
        };
        redactRow.sw.setOnCheckedChangeListener(listener);
        encryptRow.sw.setOnCheckedChangeListener(listener);

        LinearLayout buttons = ui.row();
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsLp.topMargin = ui.dp(18f);
        MaterialButton cancel = ui.button(context.getString(R.string.variant_final_share_cancel),
                VariantFinalUIKit.BUTTON_OUTLINED);
        cancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, ui.dp(50f), 0.85f);
        cancelLp.rightMargin = ui.dp(10f);
        buttons.addView(cancel, cancelLp);

        MaterialButton send = ui.button(context.getString(R.string.variant_final_share_send),
                VariantFinalUIKit.BUTTON_PRIMARY);
        send.setOnClickListener(v -> {
            final boolean doRedact = redactRow.sw.isChecked();
            final boolean doEncrypt = encryptRow.sw.isChecked();
            final String password = passphrase == null || passphrase.getText() == null
                    ? "" : passphrase.getText().toString();
            if (doEncrypt && password.trim().isEmpty()) {
                Toast.makeText(activity.getApplicationContext(),
                        R.string.variant_final_share_missing_pass, Toast.LENGTH_LONG).show();
                return;
            }
            final char[] chars = doEncrypt ? password.toCharArray() : null;
            if (passphrase != null && passphrase.getText() != null) {
                passphrase.getText().clear();
            }
            dialog.dismiss();
            Toast.makeText(activity.getApplicationContext(),
                    R.string.variant_final_share_preparing, Toast.LENGTH_SHORT).show();
            trace("share.send", "redact=" + doRedact + " encrypt=" + doEncrypt);
            final Context appContext = activity.getApplicationContext() != null
                    ? activity.getApplicationContext() : activity;
            String metrics = "";
            try {
                metrics = engine == null ? "" : engine.metricsSnapshot();
            } catch (Throwable ignored) {
                metrics = "";
            }
            final String coreMetrics = metrics;
            try {
                new Thread(() -> {
                    DebugLogShare.Result result = null;
                    try {
                        result = DebugLogShare.prepare(appContext, coreMetrics, doRedact,
                                doEncrypt, chars);
                    } catch (Throwable ex) {
                        result = null;
                    } finally {
                        if (chars != null) Arrays.fill(chars, '\0');
                    }
                    final DebugLogShare.Result prepared = result;
                    new Handler(Looper.getMainLooper()).post(() -> {
                        if (prepared == null || !prepared.ok) {
                            String reason = prepared == null ? "prepare_failed" : prepared.error;
                            trace("share.error", "reason=" + reason);
                            try {
                                Toast.makeText(appContext, appContext.getString(
                                        R.string.variant_final_share_failed, reason),
                                        Toast.LENGTH_LONG).show();
                            } catch (Throwable ignored) {
                            }
                            return;
                        }
                        boolean alive = !activity.isFinishing() && !activity.isDestroyed();
                        Context launchContext = alive ? activity : appContext;
                        try {
                            String launchError = launchPreparedLogs(launchContext, appContext,
                                    prepared);
                            if (launchError != null) {
                                trace("share.launch_error", "reason=" + launchError);
                                Toast.makeText(appContext, appContext.getString(
                                        R.string.variant_final_share_launch_failed,
                                        launchError), Toast.LENGTH_LONG).show();
                            } else {
                                trace("share.launch", "encrypted=" + prepared.encrypted);
                            }
                        } catch (Throwable ex) {
                            trace("share.launch_error", "reason=exception");
                            try {
                                Toast.makeText(appContext, appContext.getString(
                                        R.string.variant_final_share_launch_failed, "exception"),
                                        Toast.LENGTH_LONG).show();
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                }, "betterkb-log-share").start();
            } catch (Throwable ex) {
                trace("share.thread_failed", "reason=exception");
                try {
                    Toast.makeText(appContext,
                            R.string.variant_final_share_open_failed,
                            Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) {
                }
            }
        });
        buttons.addView(send, new LinearLayout.LayoutParams(0, ui.dp(50f), 1.35f));
        content.addView(buttons, buttonsLp);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.addView(content);
        dialog.setContentView(scroll);
        dialog.setOnShowListener(d -> {
            View sheet = dialog.findViewById(
                    com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) sheet.setBackgroundColor(Color.TRANSPARENT);
            VariantFinalUIKit.styleBottomSheetWindow(dialog, palette);
        });
        try {
            dialog.show();
        } catch (Throwable t) {
            trace("share.show_failed", "reason=exception");
            try {
                dialog.dismiss();
            } catch (Throwable ignored) {
            }
            return null;
        }
        return dialog;
    }

    private static String launchPreparedLogs(Context launchContext, Context appContext,
            DebugLogShare.Result result) {
        if (result == null || result.file == null || !result.file.isFile()) return "no_file";
        Uri uri;
        try {
            uri = FileProvider.getUriForFile(appContext,
                    appContext.getPackageName() + DebugLogShare.PROVIDER_SUFFIX, result.file);
        } catch (RuntimeException ex) {
            return "provider_failed";
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(result.encrypted ? DebugLogShare.MIME_ENCRYPTED : DebugLogShare.MIME_ZIP);
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.setClipData(ClipData.newRawUri("betterkb logs", uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(send,
                appContext.getString(R.string.variant_final_share_chooser_title));
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (!(launchContext instanceof Activity)) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            if (launchContext instanceof Activity) launchContext.startActivity(chooser);
            else appContext.startActivity(chooser);
        } catch (RuntimeException ex) {
            return "no_share_app";
        }
        return null;
    }

    private static final class ToggleRow {
        LinearLayout row;
        MaterialSwitch sw;
    }

    private static ToggleRow toggleRow(VariantFinalUIKit ui, String title, String sub,
            boolean checked) {
        VariantFinalPalette p = ui.p;
        ToggleRow out = new ToggleRow();
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(64f));
        row.setPadding(ui.dp(16f), ui.dp(10f), ui.dp(12f), ui.dp(10f));
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(ui.heading(title, 15.5f, p.ink));
        TextView subView = ui.body(sub, 12.5f, p.muted);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = ui.dp(2f);
        texts.addView(subView, subLp);
        row.addView(texts);
        MaterialSwitch sw = ui.switchView();
        sw.setChecked(checked);
        sw.setContentDescription(title);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = ui.dp(8f);
        row.addView(sw, swLp);
        row.setBackground(ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> sw.toggle());
        out.row = row;
        out.sw = sw;
        return out;
    }

    private interface Callback {
        void run();
    }

    private static void showWarning(Activity activity, VariantFinalUIKit ui, VariantFinalPalette p,
            DebugLogSharePolicy.Warning warning, Callback onConfirm, Callback onCancel) {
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
        int warnCard = VariantFinalPalette.readableColor(p.card, p.warn, p.ink, 4.5);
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
                VariantFinalUIKit.BUTTON_OUTLINED);
        cancel.setBackgroundTintList(android.content.res.ColorStateList.valueOf(p.card));
        cancel.setStrokeColor(android.content.res.ColorStateList.valueOf(warnCard));
        cancel.setTextColor(warnCard);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(50f));
        cancelLp.topMargin = ui.dp(18f);
        card.addView(cancel, cancelLp);
        MaterialButton confirm = ui.button(context.getString(confirmRes),
                VariantFinalUIKit.BUTTON_PRIMARY);
        confirm.setBackgroundTintList(android.content.res.ColorStateList.valueOf(warnCard));
        confirm.setTextColor(VariantFinalPalette.readableColor(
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
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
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
        DebugMetrics.increment("variant.final.share.warning." + result);
        DebugLog.i(TAG, "ev=variant.final.share.warning kind=" + kind + " result=" + result);
    }
}
