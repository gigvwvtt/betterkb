package ru.betterkb.mobile.settings;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugLogShare;
import ru.betterkb.mobile.logging.DebugLogSharePolicy;
import ru.betterkb.mobile.logging.DebugMetrics;

import java.util.Arrays;

/** Debug-only share dialog with loud confirmations for disabling privacy layers. */
public final class DebugLogShareDialog {
    private static final int WARNING_COLOR = 0xFFB3261E;

    private DebugLogShareDialog() {}

    public static void show(Context context, Engine engine) {
        if (!BuildConfig.DEBUG || context == null) return;
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        final Context appContext = app;
        Context themed = context;
        int pad = dp(context, 20);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, dp(context, 8), pad, 0);

        final CheckBox redactBox = new CheckBox(context);
        redactBox.setText(R.string.debug_share_redact);
        redactBox.setChecked(true);
        content.addView(redactBox);

        TextView redactNote = new TextView(context);
        redactNote.setText(R.string.debug_share_redact_note);
        redactNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        redactNote.setPadding(dp(context, 32), 0, 0, dp(context, 8));
        content.addView(redactNote);

        final CheckBox encryptBox = new CheckBox(context);
        encryptBox.setText(R.string.debug_share_encrypt);
        encryptBox.setChecked(true);
        content.addView(encryptBox);

        final EditText passphrase = new EditText(context);
        passphrase.setHint(R.string.debug_share_passphrase_hint);
        passphrase.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passphrase.setSingleLine(true);
        passphrase.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(passphrase);

        TextView encryptNote = new TextView(context);
        encryptNote.setText(R.string.debug_share_encrypt_note);
        encryptNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        encryptNote.setPadding(dp(context, 8), 0, 0, dp(context, 8));
        content.addView(encryptNote);

        final DebugLogSharePolicy.State[] current = {DebugLogSharePolicy.defaults()};
        final boolean[] applying = {false};
        final Runnable[] applyState = new Runnable[1];
        applyState[0] = () -> {
            applying[0] = true;
            redactBox.setChecked(current[0].redact);
            encryptBox.setChecked(current[0].encrypt);
            passphrase.setEnabled(current[0].encrypt);
            applying[0] = false;
        };
        applyState[0].run();

        CompoundButton.OnCheckedChangeListener listener = (button, checked) -> {
            if (applying[0]) return;
            boolean wantRedact = redactBox.isChecked();
            boolean wantEncrypt = encryptBox.isChecked();
            DebugLogSharePolicy.Transition transition =
                    DebugLogSharePolicy.requestChange(current[0], wantRedact, wantEncrypt);
            if (!transition.needsConfirmation) {
                current[0] = transition.state;
                applyState[0].run();
                return;
            }
            logWarning(transition.warning, "show");
            showWarningDialog(themed, transition.warning, () -> {
                current[0] = DebugLogSharePolicy.confirm(transition.proposed);
                applyState[0].run();
                logWarning(transition.warning, "confirm");
            }, () -> {
                current[0] = DebugLogSharePolicy.cancel(current[0]);
                applyState[0].run();
                logWarning(transition.warning, "cancel");
            });
        };
        redactBox.setOnCheckedChangeListener(listener);
        encryptBox.setOnCheckedChangeListener(listener);

        final AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.debug_share_dialog_title)
                .setView(content)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.debug_share_send, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    final boolean doRedact = redactBox.isChecked();
                    final boolean doEncrypt = encryptBox.isChecked();
                    final String password = passphrase.getText() == null
                            ? "" : passphrase.getText().toString();
                    if (doEncrypt && password.trim().isEmpty()) {
                        Toast.makeText(appContext, R.string.debug_share_passphrase_missing,
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    final char[] chars = doEncrypt ? password.toCharArray() : null;
                    if (passphrase.getText() != null) passphrase.getText().clear();
                    dialog.dismiss();
                    Toast.makeText(appContext, R.string.debug_share_preparing,
                            Toast.LENGTH_SHORT).show();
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
                            if (prepared == null || !prepared.ok) {
                                String reason = prepared == null ? "prepare_failed" : prepared.error;
                                Toast.makeText(appContext,
                                        appContext.getString(R.string.debug_share_failed, reason),
                                        Toast.LENGTH_LONG).show();
                                return;
                            }
                            DebugLogShare.LaunchResult launched =
                                    DebugLogShare.launch(appContext, prepared);
                            if (!launched.ok) {
                                Toast.makeText(appContext,
                                        appContext.getString(R.string.debug_share_launch_failed,
                                                launched.error),
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    }, "betterkb-log-share").start();
                }));
        dialog.show();
    }

    private interface ConfirmCallback {
        void onResult();
    }

    private static void showWarningDialog(Context context, DebugLogSharePolicy.Warning warning,
                                          ConfirmCallback onConfirm, ConfirmCallback onCancel) {
        int bodyRes;
        int confirmRes;
        switch (warning) {
            case UNREDACTED:
                bodyRes = R.string.debug_share_warning_unredacted;
                confirmRes = R.string.debug_share_warning_confirm_unredacted;
                break;
            case UNENCRYPTED:
                bodyRes = R.string.debug_share_warning_unencrypted;
                confirmRes = R.string.debug_share_warning_confirm_unencrypted;
                break;
            case UNENCRYPTED_AND_UNREDACTED:
                bodyRes = R.string.debug_share_warning_both;
                confirmRes = R.string.debug_share_warning_confirm_both;
                break;
            default:
                return;
        }
        int warningColor = WARNING_COLOR;
        int pad = dp(context, 24);
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, dp(context, 20), pad, dp(context, 8));

        TextView title = new TextView(context);
        title.setText(R.string.debug_share_warning_title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(warningColor);
        box.addView(title);

        TextView body = new TextView(context);
        body.setText(bodyRes);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        body.setTextColor(warningColor);
        body.setPadding(0, dp(context, 12), 0, 0);
        box.addView(body);

        final boolean[] resolved = {false};
        Runnable cancel = () -> {
            if (resolved[0]) return;
            resolved[0] = true;
            onCancel.onResult();
        };
        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setView(box)
                .setPositiveButton(confirmRes, (d, w) -> {
                    if (resolved[0]) return;
                    resolved[0] = true;
                    onConfirm.onResult();
                })
                .setNegativeButton(R.string.action_cancel, (d, w) -> cancel.run())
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
        DebugMetrics.increment("share.warning." + result);
        DebugLog.i("betterkb.share", "ev=share.warning kind=" + kind + " result=" + result);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
