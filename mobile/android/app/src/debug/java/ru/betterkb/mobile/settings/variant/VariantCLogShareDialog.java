package ru.betterkb.mobile.settings.variant;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugLogShare;
import ru.betterkb.mobile.logging.DebugLogSharePolicy;
import ru.betterkb.mobile.logging.DebugMetrics;

import java.util.Arrays;

/**
 * Debug-only log share sheet for variant C. Uses the shared share policy and
 * archive pipeline so redaction/encryption defaults, warnings and the actual
 * archive/share behavior stay identical to the main settings screen.
 */
final class VariantCLogShareDialog {
    private VariantCLogShareDialog() {}

    static void show(Activity activity, Engine engine) {
        if (!BuildConfig.DEBUG || activity == null || activity.isFinishing()) return;
        final Context context = activity;
        final Context appContext = activity.getApplicationContext() != null
                ? activity.getApplicationContext() : activity;
        final int pad = VariantCPalette.dp(context, 20f);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, VariantCPalette.dp(context, 8f), pad, 0);

        final SwitchMaterial redactSwitch = new SwitchMaterial(context);
        redactSwitch.setContentDescription(context.getString(R.string.variant_c_share_redact));
        final SwitchMaterial encryptSwitch = new SwitchMaterial(context);
        encryptSwitch.setContentDescription(context.getString(R.string.variant_c_share_encrypt));

        content.addView(switchBlock(context,
                context.getString(R.string.variant_c_share_redact),
                context.getString(R.string.variant_c_share_redact_note), redactSwitch));

        final EditText passphrase = new EditText(context);
        passphrase.setHint(R.string.variant_c_share_password_hint);
        passphrase.setContentDescription(context.getString(R.string.variant_c_share_password_hint));
        passphrase.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passphrase.setSingleLine(true);
        passphrase.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        passphrase.setTextColor(VariantCPalette.INK);
        passphrase.setHintTextColor(VariantCPalette.MUTED);
        passphrase.setBackground(VariantCPalette.roundStroke(context,
                VariantCPalette.WHITE, VariantCPalette.LINE, 1f, 14f));
        passphrase.setPadding(VariantCPalette.dp(context, 14f), VariantCPalette.dp(context, 12f),
                VariantCPalette.dp(context, 14f), VariantCPalette.dp(context, 12f));
        LinearLayout.LayoutParams passLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        passLp.topMargin = VariantCPalette.dp(context, 12f);
        passLp.bottomMargin = VariantCPalette.dp(context, 12f);
        content.addView(passphrase, passLp);

        content.addView(switchBlock(context,
                context.getString(R.string.variant_c_share_encrypt),
                context.getString(R.string.variant_c_share_encrypt_note), encryptSwitch));

        final DebugLogSharePolicy.State[] current = {DebugLogSharePolicy.defaults()};
        final boolean[] applying = {false};
        final Runnable[] applyState = new Runnable[1];
        applyState[0] = () -> {
            applying[0] = true;
            redactSwitch.setChecked(current[0].redact);
            encryptSwitch.setChecked(current[0].encrypt);
            passphrase.setEnabled(current[0].encrypt);
            passphrase.setAlpha(current[0].encrypt ? 1f : 0.45f);
            applying[0] = false;
        };
        applyState[0].run();

        CompoundButton.OnCheckedChangeListener listener = (button, checked) -> {
            if (applying[0]) return;
            boolean wantRedact = redactSwitch.isChecked();
            boolean wantEncrypt = encryptSwitch.isChecked();
            DebugLogSharePolicy.Transition transition =
                    DebugLogSharePolicy.requestChange(current[0], wantRedact, wantEncrypt);
            if (!transition.needsConfirmation) {
                current[0] = transition.state;
                applyState[0].run();
                return;
            }
            logWarning(transition.warning, "show");
            showWarningDialog(activity, transition.warning, () -> {
                current[0] = DebugLogSharePolicy.confirm(transition.proposed);
                applyState[0].run();
                logWarning(transition.warning, "confirm");
            }, () -> {
                current[0] = DebugLogSharePolicy.cancel(current[0]);
                applyState[0].run();
                logWarning(transition.warning, "cancel");
            });
        };
        redactSwitch.setOnCheckedChangeListener(listener);
        encryptSwitch.setOnCheckedChangeListener(listener);

        final AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.variant_c_share_title)
                .setView(content)
                .setNegativeButton(R.string.variant_c_share_cancel, null)
                .setPositiveButton(R.string.variant_c_share_send, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    final boolean doRedact = redactSwitch.isChecked();
                    final boolean doEncrypt = encryptSwitch.isChecked();
                    final String password = passphrase.getText() == null
                            ? "" : passphrase.getText().toString();
                    if (doEncrypt && password.trim().isEmpty()) {
                        Toast.makeText(appContext,
                                R.string.variant_c_share_password_missing,
                                Toast.LENGTH_LONG).show();
                        passphrase.requestFocus();
                        return;
                    }
                    final char[] chars = doEncrypt ? password.toCharArray() : null;
                    if (passphrase.getText() != null) passphrase.getText().clear();
                    dialog.dismiss();
                    Toast.makeText(appContext, R.string.variant_c_share_preparing,
                            Toast.LENGTH_SHORT).show();
                    final String coreMetrics = engine == null ? "" : engine.metricsSnapshot();
                    if (DebugLog.isEnabled()) {
                        DebugMetrics.increment("variant.c.share.attempt");
                        DebugLog.i("betterkb.variant.c", "ev=variant.c.share.attempt redact="
                                + doRedact + " encrypted=" + doEncrypt);
                    }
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
                            if (prepared == null || !prepared.ok) {
                                String reason = prepared == null ? "prepare_failed" : prepared.error;
                                if (DebugLog.isEnabled()) {
                                    DebugMetrics.increment("variant.c.share.error");
                                    DebugLog.w("betterkb.variant.c", "ev=variant.c.share result=error reason="
                                            + reason);
                                }
                                Toast.makeText(appContext,
                                        appContext.getString(R.string.variant_c_share_failed, reason),
                                        Toast.LENGTH_LONG).show();
                                return;
                            }
                            if (DebugLog.isEnabled()) {
                                DebugMetrics.increment("variant.c.share.prepare.ok");
                                DebugLog.i("betterkb.variant.c", "ev=variant.c.share.prepare redacted="
                                        + prepared.redacted + " encrypted=" + prepared.encrypted
                                        + " files=" + prepared.logFiles + " bytes=" + prepared.bytes);
                            }
                            DebugLogShare.LaunchResult launched =
                                    DebugLogShare.launch(appContext, prepared);
                            if (!launched.ok) {
                                if (DebugLog.isEnabled()) {
                                    DebugMetrics.increment("variant.c.share.launch.error");
                                    DebugLog.w("betterkb.variant.c", "ev=variant.c.share.launch result=error reason="
                                            + launched.error);
                                }
                                Toast.makeText(appContext,
                                        appContext.getString(
                                                R.string.variant_c_share_launch_failed,
                                                launched.error),
                                        Toast.LENGTH_LONG).show();
                            } else if (DebugLog.isEnabled()) {
                                DebugMetrics.increment("variant.c.share.launch.ok");
                                DebugLog.i("betterkb.variant.c", "ev=variant.c.share.launch result=ok");
                            }
                        });
                    }, "betterkb-variant-c-log-share").start();
                }));
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("variant.c.share.dialog");
            DebugLog.i("betterkb.variant.c", "ev=variant.c.share.dialog");
        }
        dialog.show();
    }

    private static LinearLayout switchBlock(Context context, String title, String note,
            SwitchMaterial toggle) {
        LinearLayout block = new LinearLayout(context);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(0, VariantCPalette.dp(context, 6f), 0, VariantCPalette.dp(context, 4f));

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView label = new TextView(context);
        label.setText(title);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        label.setTextColor(VariantCPalette.INK);
        label.setTypeface(VariantCPalette.typeface(context, 2));
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(label);
        row.addView(toggle);
        block.addView(row);

        TextView contentNote = new TextView(context);
        contentNote.setText(note);
        contentNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        contentNote.setTextColor(VariantCPalette.MUTED);
        contentNote.setPadding(0, VariantCPalette.dp(context, 2f), 0,
                VariantCPalette.dp(context, 4f));
        block.addView(contentNote);
        return block;
    }

    private interface ConfirmCallback {
        void onResult();
    }

    private static void showWarningDialog(Activity activity,
            DebugLogSharePolicy.Warning warning,
            ConfirmCallback onConfirm, ConfirmCallback onCancel) {
        int bodyRes;
        int confirmRes;
        switch (warning) {
            case UNREDACTED:
                bodyRes = R.string.variant_c_share_warning_unredacted;
                confirmRes = R.string.variant_c_share_warning_confirm_unredacted;
                break;
            case UNENCRYPTED:
                bodyRes = R.string.variant_c_share_warning_unencrypted;
                confirmRes = R.string.variant_c_share_warning_confirm_unencrypted;
                break;
            case UNENCRYPTED_AND_UNREDACTED:
                bodyRes = R.string.variant_c_share_warning_both;
                confirmRes = R.string.variant_c_share_warning_confirm_both;
                break;
            default:
                return;
        }
        int pad = VariantCPalette.dp(activity, 24f);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, VariantCPalette.dp(activity, 20f), pad,
                VariantCPalette.dp(activity, 8f));

        TextView title = new TextView(activity);
        title.setText(R.string.variant_c_share_warning_title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f);
        title.setTypeface(VariantCPalette.typeface(activity, 2), Typeface.BOLD);
        title.setTextColor(VariantCPalette.DANGER);
        box.addView(title);

        TextView body = new TextView(activity);
        body.setText(bodyRes);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        body.setTextColor(VariantCPalette.DANGER);
        body.setPadding(0, VariantCPalette.dp(activity, 12f), 0, 0);
        box.addView(body);

        final boolean[] resolved = {false};
        Runnable cancel = () -> {
            if (resolved[0]) return;
            resolved[0] = true;
            onCancel.onResult();
        };
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(box)
                .setPositiveButton(confirmRes, (d, w) -> {
                    if (resolved[0]) return;
                    resolved[0] = true;
                    onConfirm.onResult();
                })
                .setNegativeButton(R.string.variant_c_share_warning_cancel,
                        (d, w) -> cancel.run())
                .create();
        dialog.setOnCancelListener(d -> cancel.run());
        dialog.setOnDismissListener(d -> cancel.run());
        dialog.show();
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
        DebugMetrics.increment("variant.c.share.warning." + result + "." + kind);
        DebugLog.i("betterkb.variant.c", "ev=variant.c.share.warning kind=" + kind
                + " result=" + result);
    }
}
