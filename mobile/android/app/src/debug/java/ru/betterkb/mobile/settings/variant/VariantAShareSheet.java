package ru.betterkb.mobile.settings.variant;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.File;
import java.util.Arrays;
import java.util.Locale;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugLogShare;
import ru.betterkb.mobile.logging.DebugLogSharePolicy;
import ru.betterkb.mobile.logging.DebugMetrics;

/** Debug-only share flow: bottom sheet, protection policy and giant warning. */
final class VariantAShareSheet {
    private static final String TAG = "betterkb.variant.a";

    static final class LogStats {
        final int files;
        final long bytes;

        LogStats(int files, long bytes) {
            this.files = files;
            this.bytes = bytes;
        }

        String kbLabel() {
            if (bytes <= 0L) return "0";
            double kb = bytes / 1024.0;
            if (kb < 10.0) return String.format(Locale.ROOT, "%.1f", kb);
            return String.valueOf(Math.round(kb));
        }
    }

    private VariantAShareSheet() {
    }

    static LogStats logStats(Context context) {
        File dir = new File(context.getFilesDir(), "logs");
        int count = 0;
        long bytes = 0L;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f != null && f.isFile()) {
                    count++;
                    bytes += f.length();
                }
            }
        }
        return new LogStats(count, bytes);
    }

    private static void logEvent(String line, String metric) {
        if (DebugLog.isEnabled()) DebugLog.i(TAG, line);
        if (metric != null && !metric.isEmpty()) DebugMetrics.increment(metric);
    }

    static void show(Activity activity, Engine engine) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        try {
            showInternal(activity, engine);
        } catch (RuntimeException ex) {
            logEvent("ev=variant.a.share.open result=error reason="
                    + ex.getClass().getSimpleName(), "variant.a.share.open.error");
            Context app = activity.getApplicationContext() != null
                    ? activity.getApplicationContext() : activity;
            Toast.makeText(app, R.string.variant_a_share_sheet_failed,
                    Toast.LENGTH_LONG).show();
        }
    }

    private static void showInternal(Activity activity, Engine engine) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (engine != null && engine.isOpen()) {
            VariantAUi.applyTheme(activity, engine.theme());
        }
        final Context app = activity.getApplicationContext() != null
                ? activity.getApplicationContext() : activity;
        final LogStats stats = logStats(activity);
        final int metricsCount = DebugMetrics.size();
        logEvent("ev=variant.a.share.open files=" + stats.files + " bytes=" + stats.bytes,
                "variant.a.share.open");

        final BottomSheetDialog dialog = new BottomSheetDialog(activity);
        final DebugLogSharePolicy.State[] state = {DebugLogSharePolicy.defaults()};
        final boolean[] applying = {false};

        LinearLayout root = VariantAUi.vertical(activity);
        root.setBackground(VariantAUi.topRounded(activity, VariantAUi.PAPER, 28f));
        int sheetHeight = Math.round(activity.getResources().getDisplayMetrics().heightPixels * 0.93f);
        root.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, sheetHeight));

        View handle = new View(activity);
        handle.setBackground(VariantAUi.rounded(activity, VariantAUi.LINE_STRONG, 2f));
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(activity, 40), VariantAUi.dp(activity, 4));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.topMargin = VariantAUi.dp(activity, 10);
        root.addView(handle, handleLp);

        LinearLayout header = VariantAUi.horizontal(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(VariantAUi.dp(activity, 20), VariantAUi.dp(activity, 10),
                VariantAUi.dp(activity, 14), VariantAUi.dp(activity, 10));
        LinearLayout headerCopy = VariantAUi.vertical(activity);
        headerCopy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView kicker = VariantAUi.eyebrow(activity,
                activity.getString(R.string.variant_a_share_eyebrow), VariantAUi.TEAL);
        headerCopy.addView(kicker);
        TextView title = VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_title), 24f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = VariantAUi.dp(activity, 3);
        headerCopy.addView(title, titleLp);
        header.addView(headerCopy);
        header.addView(VariantAUi.roundIconButton(activity, R.drawable.variant_a_ic_close,
                VariantAUi.INK, activity.getString(R.string.variant_a_close),
                v -> dialog.dismiss()));
        root.addView(header);

        ScrollView scroll = new ScrollView(activity);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout content = VariantAUi.vertical(activity);
        content.setPadding(VariantAUi.dp(activity, 18), VariantAUi.dp(activity, 2),
                VariantAUi.dp(activity, 18), VariantAUi.dp(activity, 12));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // File card.
        LinearLayout fileCard = VariantAUi.horizontal(activity);
        fileCard.setGravity(Gravity.CENTER_VERTICAL);
        fileCard.setPadding(VariantAUi.dp(activity, 10), VariantAUi.dp(activity, 10),
                VariantAUi.dp(activity, 10), VariantAUi.dp(activity, 10));
        fileCard.setBackground(VariantAUi.roundedStroke(activity, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 16f));
        FrameLayout fileIconBox = new FrameLayout(activity);
        fileIconBox.setBackground(VariantAUi.rounded(activity, VariantAUi.STRONG, 12f));
        View fileIcon = VariantAUi.icon(activity, R.drawable.variant_a_ic_archive,
                VariantAUi.CREAM, 20);
        FrameLayout.LayoutParams fileIconLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(activity, 20), VariantAUi.dp(activity, 20));
        fileIconLp.gravity = Gravity.CENTER;
        fileIconBox.addView(fileIcon, fileIconLp);
        LinearLayout.LayoutParams iconBoxLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(activity, 42), VariantAUi.dp(activity, 42));
        iconBoxLp.rightMargin = VariantAUi.dp(activity, 10);
        fileCard.addView(fileIconBox, iconBoxLp);
        LinearLayout fileCopy = VariantAUi.vertical(activity);
        fileCopy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fileCopy.addView(VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_file_name), 13.5f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        TextView fileMeta = VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_file_meta, stats.files,
                        stats.kbLabel(), metricsCount), 11.5f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = VariantAUi.dp(activity, 2);
        fileCopy.addView(fileMeta, metaLp);
        fileCard.addView(fileCopy);
        TextView sizePill = VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_size, stats.kbLabel()),
                10.5f, VariantAUi.INK2, VariantAUi.WEIGHT_BOLD);
        sizePill.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        sizePill.setPadding(VariantAUi.dp(activity, 7), VariantAUi.dp(activity, 4),
                VariantAUi.dp(activity, 7), VariantAUi.dp(activity, 4));
        sizePill.setBackground(VariantAUi.roundedStroke(activity, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 8f));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.leftMargin = VariantAUi.dp(activity, 8);
        fileCard.addView(sizePill, pillLp);
        LinearLayout.LayoutParams fileCardLp = VariantAUi.lpMatchWrap(activity, 0);
        content.addView(fileCard, fileCardLp);

        // Redact card.
        LinearLayout redactCard = VariantAUi.vertical(activity);
        redactCard.setPadding(VariantAUi.dp(activity, 12), VariantAUi.dp(activity, 12),
                VariantAUi.dp(activity, 12), VariantAUi.dp(activity, 12));
        LinearLayout redactHead = VariantAUi.horizontal(activity);
        redactHead.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout redactIconBox = new FrameLayout(activity);
        redactIconBox.setBackground(VariantAUi.rounded(activity, VariantAUi.TEAL_SOFT, 12f));
        ImageView redactIcon = VariantAUi.icon(activity, R.drawable.variant_a_ic_eyeoff,
                VariantAUi.TEAL, 20);
        FrameLayout.LayoutParams riLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(activity, 20), VariantAUi.dp(activity, 20));
        riLp.gravity = Gravity.CENTER;
        redactIconBox.addView(redactIcon, riLp);
        LinearLayout.LayoutParams redactIconBoxLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(activity, 40), VariantAUi.dp(activity, 40));
        redactIconBoxLp.rightMargin = VariantAUi.dp(activity, 10);
        redactHead.addView(redactIconBox, redactIconBoxLp);
        LinearLayout redactCopy = VariantAUi.vertical(activity);
        redactCopy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        redactCopy.addView(VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_redact_title), 15f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        TextView redactSub = VariantAUi.text(activity, "", 11f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = VariantAUi.dp(activity, 2);
        redactCopy.addView(redactSub, subLp);
        redactHead.addView(redactCopy);
        final MaterialSwitch swRedact = VariantAUi.newSwitch(activity, true, VariantAUi.TEAL);
        swRedact.setContentDescription(activity.getString(R.string.variant_a_share_redact_title));
        redactHead.addView(swRedact);
        redactCard.addView(redactHead);
        TextView redactDesc = VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_redact_desc), 12f,
                VariantAUi.INK2, VariantAUi.WEIGHT_REGULAR);
        redactDesc.setLineSpacing(0f, 1.25f);
        LinearLayout.LayoutParams descLp = VariantAUi.lpMatchWrap(activity, 8);
        redactCard.addView(redactDesc, descLp);
        LinearLayout previewBox = VariantAUi.horizontal(activity);
        previewBox.setGravity(Gravity.CENTER_VERTICAL);
        previewBox.setPadding(VariantAUi.dp(activity, 10), VariantAUi.dp(activity, 9),
                VariantAUi.dp(activity, 8), VariantAUi.dp(activity, 9));
        LinearLayout.LayoutParams previewLp = VariantAUi.lpMatchWrap(activity, 9);
        redactCard.addView(previewBox, previewLp);
        TextView previewText = VariantAUi.text(activity, "", 11.5f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_MEDIUM);
        previewText.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        previewText.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        previewBox.addView(previewText);
        TextView previewTag = VariantAUi.text(activity, "", 9f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD);
        previewTag.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        previewTag.setPadding(VariantAUi.dp(activity, 6), VariantAUi.dp(activity, 3),
                VariantAUi.dp(activity, 6), VariantAUi.dp(activity, 3));
        previewBox.addView(previewTag);
        content.addView(redactCard);

        // Encrypt card.
        LinearLayout encryptCard = VariantAUi.vertical(activity);
        encryptCard.setPadding(VariantAUi.dp(activity, 12), VariantAUi.dp(activity, 12),
                VariantAUi.dp(activity, 12), VariantAUi.dp(activity, 12));
        LinearLayout encryptHead = VariantAUi.horizontal(activity);
        encryptHead.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout encryptIconBox = new FrameLayout(activity);
        encryptIconBox.setBackground(VariantAUi.rounded(activity, VariantAUi.TEAL_SOFT, 12f));
        ImageView encryptIcon = VariantAUi.icon(activity, R.drawable.variant_a_ic_lock,
                VariantAUi.TEAL, 20);
        FrameLayout.LayoutParams eiLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(activity, 20), VariantAUi.dp(activity, 20));
        eiLp.gravity = Gravity.CENTER;
        encryptIconBox.addView(encryptIcon, eiLp);
        LinearLayout.LayoutParams encryptIconBoxLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(activity, 40), VariantAUi.dp(activity, 40));
        encryptIconBoxLp.rightMargin = VariantAUi.dp(activity, 10);
        encryptHead.addView(encryptIconBox, encryptIconBoxLp);
        LinearLayout encryptCopy = VariantAUi.vertical(activity);
        encryptCopy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        encryptCopy.addView(VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_encrypt_title), 15f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        TextView encryptSub = VariantAUi.text(activity, "", 11f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        LinearLayout.LayoutParams encSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        encSubLp.topMargin = VariantAUi.dp(activity, 2);
        encryptCopy.addView(encryptSub, encSubLp);
        encryptHead.addView(encryptCopy);
        final MaterialSwitch swEncrypt = VariantAUi.newSwitch(activity, true, VariantAUi.TEAL);
        swEncrypt.setContentDescription(activity.getString(R.string.variant_a_share_encrypt_title));
        encryptHead.addView(swEncrypt);
        encryptCard.addView(encryptHead);
        TextView encryptDesc = VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_encrypt_desc), 12f,
                VariantAUi.INK2, VariantAUi.WEIGHT_REGULAR);
        encryptDesc.setLineSpacing(0f, 1.25f);
        LinearLayout.LayoutParams encDescLp = VariantAUi.lpMatchWrap(activity, 8);
        encryptCard.addView(encryptDesc, encDescLp);

        LinearLayout passBlock = VariantAUi.vertical(activity);
        VariantAUi.InputBox passBox = VariantAUi.input(activity,
                activity.getString(R.string.variant_a_share_pass_hint),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                android.view.inputmethod.EditorInfo.IME_ACTION_DONE,
                VariantAUi.TEAL, R.drawable.variant_a_ic_lock, true);
        passBox.box.setEndIconMode(com.google.android.material.textfield.TextInputLayout
                .END_ICON_PASSWORD_TOGGLE);
        passBox.box.setEndIconTintList(ColorStateList.valueOf(VariantAUi.MUTED));
        LinearLayout.LayoutParams passFieldLp = VariantAUi.lpMatchWrap(activity, 10);
        passBlock.addView(passBox.box, passFieldLp);
        final EditText pass = passBox.edit;
        pass.setContentDescription(activity.getString(R.string.variant_a_share_pass_hint));
        TextView passHelp = VariantAUi.text(activity,
                activity.getString(R.string.variant_a_share_pass_note), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        passHelp.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams helpLp = VariantAUi.lpMatchWrap(activity, 6);
        passBlock.addView(passHelp, helpLp);
        encryptCard.addView(passBlock);
        content.addView(encryptCard);

        LinearLayout summaryBox = VariantAUi.horizontal(activity);
        summaryBox.setGravity(Gravity.TOP);
        summaryBox.setPadding(VariantAUi.dp(activity, 11), VariantAUi.dp(activity, 10),
                VariantAUi.dp(activity, 11), VariantAUi.dp(activity, 10));
        ImageView summaryIcon = VariantAUi.icon(activity, R.drawable.variant_a_ic_shield,
                VariantAUi.OK, 17);
        LinearLayout.LayoutParams sumIconLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(activity, 17), VariantAUi.dp(activity, 17));
        sumIconLp.rightMargin = VariantAUi.dp(activity, 7);
        sumIconLp.topMargin = VariantAUi.dp(activity, 1);
        summaryBox.addView(summaryIcon, sumIconLp);
        TextView summaryText = VariantAUi.text(activity, "", 12f, VariantAUi.OK,
                VariantAUi.WEIGHT_MEDIUM);
        summaryText.setLineSpacing(0f, 1.25f);
        summaryText.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        summaryBox.addView(summaryText);
        LinearLayout.LayoutParams sumLp = VariantAUi.lpMatchWrap(activity, 10);
        content.addView(summaryBox, sumLp);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scroll, scrollLp);

        LinearLayout footer = VariantAUi.vertical(activity);
        footer.setBackground(VariantAUi.rounded(activity, VariantAUi.PAPER2, 18f));
        footer.setPadding(VariantAUi.dp(activity, 18), VariantAUi.dp(activity, 10),
                VariantAUi.dp(activity, 18), VariantAUi.dp(activity, 22));
        final VariantATactileButton send = VariantAUi.inkButton(activity,
                activity.getString(R.string.variant_a_share_send));
        send.setLayoutParams(VariantAUi.lpMatchWrap(activity, 0));
        footer.addView(send);
        TextView sendNote = VariantAUi.text(activity, "", 11.5f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_MEDIUM);
        sendNote.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams noteLp = VariantAUi.lpMatchWrap(activity, 7);
        footer.addView(sendNote, noteLp);
        root.addView(footer);

        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                boolean redact = state[0].redact;
                boolean encrypt = state[0].encrypt;
                applying[0] = true;
                swRedact.setChecked(redact);
                swEncrypt.setChecked(encrypt);
                applying[0] = false;

                redactSub.setText(activity.getString(redact
                        ? R.string.variant_a_share_redact_on
                        : R.string.variant_a_share_redact_off));
                encryptSub.setText(activity.getString(encrypt
                        ? R.string.variant_a_share_encrypt_on
                        : R.string.variant_a_share_encrypt_off));
                redactCard.setBackground(VariantAUi.roundedStroke(activity,
                        redact ? VariantAUi.PAPER2 : VariantAUi.DANGER_SOFT,
                        redact ? VariantAUi.LINE : 0x55CF2E24, redact ? 1f : 1.5f, 18f));
                encryptCard.setBackground(VariantAUi.roundedStroke(activity,
                        encrypt ? VariantAUi.PAPER2 : VariantAUi.DANGER_SOFT,
                        encrypt ? VariantAUi.LINE : 0x55CF2E24, encrypt ? 1f : 1.5f, 18f));
                redactIconBox.setBackground(VariantAUi.rounded(activity,
                        redact ? VariantAUi.TEAL_SOFT : VariantAUi.DANGER_SOFT, 12f));
                redactIcon.setImageResource(redact
                        ? R.drawable.variant_a_ic_eyeoff : R.drawable.variant_a_ic_warning);
                redactIcon.setImageTintList(ColorStateList.valueOf(
                        redact ? VariantAUi.TEAL : VariantAUi.DANGER));
                encryptIconBox.setBackground(VariantAUi.rounded(activity,
                        encrypt ? VariantAUi.TEAL_SOFT : VariantAUi.DANGER_SOFT, 12f));
                encryptIcon.setImageResource(encrypt
                        ? R.drawable.variant_a_ic_lock : R.drawable.variant_a_ic_warning);
                encryptIcon.setImageTintList(ColorStateList.valueOf(
                        encrypt ? VariantAUi.TEAL : VariantAUi.DANGER));

                previewBox.setBackground(VariantAUi.rounded(activity,
                        redact ? VariantAUi.STRONG : 0xFF7F1D1D, 12f));
                previewText.setText(activity.getString(redact
                        ? R.string.variant_a_share_redact_preview_on
                        : R.string.variant_a_share_redact_preview_off));
                previewTag.setText(activity.getString(redact
                        ? R.string.variant_a_share_redact_tag_on
                        : R.string.variant_a_share_redact_tag_off));
                previewTag.setBackground(VariantAUi.rounded(activity,
                        redact ? 0xFF1F4A40 : 0x55FFFFFF, 7f));

                String password = pass.getText() == null ? "" : pass.getText().toString();
                boolean hasPass = !password.trim().isEmpty();
                boolean needPass = encrypt && !hasPass;
                passBlock.setVisibility(encrypt ? View.VISIBLE : View.GONE);
                pass.setEnabled(encrypt);
                passBox.setStrokeColor(needPass ? VariantAUi.DANGER : VariantAUi.LINE_STRONG);
                if (needPass) {
                    passHelp.setText(R.string.variant_a_share_pass_error);
                    passHelp.setTextColor(VariantAUi.DANGER_DEEP);
                } else {
                    passHelp.setText(R.string.variant_a_share_pass_note);
                    passHelp.setTextColor(VariantAUi.MUTED);
                }

                boolean danger;
                int summaryRes;
                if (!redact && !encrypt) {
                    danger = true;
                    summaryRes = R.string.variant_a_share_summary_none;
                } else if (!redact) {
                    danger = true;
                    summaryRes = R.string.variant_a_share_summary_no_redact;
                } else if (!encrypt) {
                    danger = true;
                    summaryRes = R.string.variant_a_share_summary_no_encrypt;
                } else if (needPass) {
                    danger = false;
                    summaryRes = R.string.variant_a_share_summary_need_pass;
                } else {
                    danger = false;
                    summaryRes = R.string.variant_a_share_summary_ok;
                }
                summaryBox.setBackground(VariantAUi.rounded(activity,
                        danger ? VariantAUi.DANGER_SOFT : VariantAUi.OK_SOFT, 14f));
                summaryText.setText(activity.getString(summaryRes));
                summaryText.setTextColor(danger ? VariantAUi.DANGER_DEEP : VariantAUi.OK_DEEP);
                summaryIcon.setImageResource(danger
                        ? R.drawable.variant_a_ic_warning : R.drawable.variant_a_ic_shield);
                summaryIcon.setImageTintList(ColorStateList.valueOf(
                        danger ? VariantAUi.DANGER : VariantAUi.OK));

                send.setEnabled(!needPass);
                send.setAlpha(needPass ? 0.42f : 1f);
                if (needPass) {
                    sendNote.setText(R.string.variant_a_share_foot_error);
                    sendNote.setTextColor(VariantAUi.DANGER_DEEP);
                } else {
                    sendNote.setText(R.string.variant_a_share_foot);
                    sendNote.setTextColor(VariantAUi.MUTED);
                }
            }
        };

        CompoundButton.OnCheckedChangeListener toggleListener = (button, checked) -> {
            if (applying[0]) return;
            boolean wantRedact = swRedact.isChecked();
            boolean wantEncrypt = swEncrypt.isChecked();
            DebugLogSharePolicy.Transition transition =
                    DebugLogSharePolicy.requestChange(state[0], wantRedact, wantEncrypt);
            if (!transition.needsConfirmation) {
                state[0] = transition.state;
                refresh.run();
                return;
            }
            logWarning(transition.warning, "show");
            showWarning(activity, transition.warning, () -> {
                state[0] = DebugLogSharePolicy.confirm(transition.proposed);
                refresh.run();
            }, () -> {
                state[0] = DebugLogSharePolicy.cancel(state[0]);
                refresh.run();
            });
        };
        swRedact.setOnCheckedChangeListener(toggleListener);
        swEncrypt.setOnCheckedChangeListener(toggleListener);
        pass.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                refresh.run();
            }
        });
        refresh.run();

        send.setOnClickListener(v -> {
            boolean doRedact = state[0].redact;
            boolean doEncrypt = state[0].encrypt;
            String password = pass.getText() == null ? "" : pass.getText().toString();
            if (doEncrypt && password.trim().isEmpty()) {
                Toast.makeText(app, R.string.variant_a_share_pass_error,
                        Toast.LENGTH_LONG).show();
                return;
            }
            final char[] chars = doEncrypt ? password.toCharArray() : null;
            if (pass.getText() != null) pass.getText().clear();
            dialog.dismiss();
            Toast.makeText(app, R.string.variant_a_share_preparing,
                    Toast.LENGTH_SHORT).show();
            final String coreMetrics = engine == null ? "" : engine.metricsSnapshot();
            new Thread(() -> {
                DebugLogShare.Result result = null;
                String failure = "prepare_failed";
                try {
                    result = DebugLogShare.prepare(app, coreMetrics, doRedact,
                            doEncrypt, chars);
                } catch (Throwable ex) {
                    failure = ex.getClass().getSimpleName();
                } finally {
                    if (chars != null) Arrays.fill(chars, '\0');
                }
                final DebugLogShare.Result prepared = result;
                final String failedReason = failure;
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (prepared == null || !prepared.ok) {
                        String reason = prepared == null ? failedReason : prepared.error;
                        logEvent("ev=variant.a.share.prepare redacted=" + doRedact
                                + " encrypted=" + doEncrypt + " result=error reason=" + reason,
                                "variant.a.share.prepare.error");
                        Toast.makeText(app, app.getString(
                                R.string.variant_a_share_failed, reason),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    logEvent("ev=variant.a.share.prepare redacted=" + doRedact
                            + " encrypted=" + doEncrypt + " files=" + prepared.logFiles
                            + " bytes=" + prepared.bytes + " result=ok",
                            "variant.a.share.prepare.ok");
                    Toast.makeText(app, R.string.variant_a_share_ready_toast,
                            Toast.LENGTH_SHORT).show();
                    DebugLogShare.LaunchResult launched =
                            DebugLogShare.launch(app, prepared);
                    if (!launched.ok) {
                        logEvent("ev=variant.a.share.launch result=error reason="
                                + launched.error, "variant.a.share.launch.error");
                        Toast.makeText(app, app.getString(
                                R.string.variant_a_share_launch_failed, launched.error),
                                Toast.LENGTH_LONG).show();
                    } else {
                        logEvent("ev=variant.a.share.launch redacted=" + prepared.redacted
                                + " encrypted=" + prepared.encrypted + " result=ok",
                                "variant.a.share.launch.ok");
                    }
                });
            }, "betterkb-variant-a-share").start();
        });

        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnShowListener(d -> {
            Window window = dialog.getWindow();
            if (window != null) {
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                        Color.TRANSPARENT));
            }
            BottomSheetBehavior<FrameLayout> behavior = dialog.getBehavior();
            if (behavior != null) {
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        dialog.show();
    }

    private static void showWarning(Activity activity, DebugLogSharePolicy.Warning warning,
                                    Runnable onConfirm, Runnable onCancel) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        try {
            showWarningInternal(activity, warning, onConfirm, onCancel);
        } catch (RuntimeException ex) {
            logWarning(warning, "error");
            Toast.makeText(activity.getApplicationContext(),
                    R.string.variant_a_share_warning_failed, Toast.LENGTH_LONG).show();
        }
    }

    private static void showWarningInternal(Activity activity,
                                            DebugLogSharePolicy.Warning warning,
                                            Runnable onConfirm, Runnable onCancel) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        int bodyRes;
        int confirmRes;
        int[] risks;
        String[] highlights;
        switch (warning) {
            case UNENCRYPTED:
                bodyRes = R.string.variant_a_warn_body_unencrypted;
                confirmRes = R.string.variant_a_warn_confirm_unencrypted;
                risks = new int[]{R.string.variant_a_warn_risk_encrypt,
                        R.string.variant_a_warn_risk_chat};
                highlights = new String[]{activity.getString(R.string.variant_a_warn_hl_encryption)};
                break;
            case UNREDACTED:
                bodyRes = R.string.variant_a_warn_body_unredacted;
                confirmRes = R.string.variant_a_warn_confirm_unredacted;
                risks = new int[]{R.string.variant_a_warn_risk_words,
                        R.string.variant_a_warn_risk_anyone};
                highlights = new String[]{activity.getString(R.string.variant_a_warn_hl_words)};
                break;
            case UNENCRYPTED_AND_UNREDACTED:
                bodyRes = R.string.variant_a_warn_body_both;
                confirmRes = R.string.variant_a_warn_confirm_both;
                risks = new int[]{R.string.variant_a_warn_risk_encrypt,
                        R.string.variant_a_warn_risk_words,
                        R.string.variant_a_warn_risk_anyone};
                highlights = new String[]{
                        activity.getString(R.string.variant_a_warn_hl_encryption),
                        activity.getString(R.string.variant_a_warn_hl_words)};
                break;
            default:
                return;
        }

        final Dialog warningDialog = new Dialog(activity);
        warningDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        warningDialog.setCancelable(true);
        warningDialog.setCanceledOnTouchOutside(false);
        LinearLayout root = VariantAUi.vertical(activity);
        root.setBackgroundColor(VariantAUi.WARN_RED);
        root.addView(new HazardStripesView(activity), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantAUi.dp(activity, 16)));

        FrameLayout middle = new FrameLayout(activity);
        middle.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        TextView giant = VariantAUi.text(activity, "!", 310f, 0x21151410,
                VariantAUi.WEIGHT_BOLD);
        giant.setRotation(8f);
        giant.setIncludeFontPadding(false);
        FrameLayout.LayoutParams giantLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        giantLp.gravity = Gravity.TOP | Gravity.END;
        giantLp.topMargin = VariantAUi.dp(activity, -62);
        giantLp.rightMargin = VariantAUi.dp(activity, -34);
        middle.addView(giant, giantLp);

        LinearLayout inner = VariantAUi.vertical(activity);
        inner.setGravity(Gravity.CENTER_VERTICAL);
        inner.setPadding(VariantAUi.dp(activity, 20), VariantAUi.dp(activity, 16),
                VariantAUi.dp(activity, 20), VariantAUi.dp(activity, 12));
        FrameLayout.LayoutParams innerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        middle.addView(inner, innerLp);

        LinearLayout kickerRow = VariantAUi.horizontal(activity);
        kickerRow.setGravity(Gravity.CENTER_VERTICAL);
        View warnIcon = VariantAUi.icon(activity, R.drawable.variant_a_ic_warning,
                VariantAUi.WARN_YELLOW_TEXT, 16);
        LinearLayout.LayoutParams warnIconLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(activity, 16), VariantAUi.dp(activity, 16));
        warnIconLp.rightMargin = VariantAUi.dp(activity, 6);
        kickerRow.addView(warnIcon, warnIconLp);
        TextView kicker = VariantAUi.eyebrow(activity,
                activity.getString(R.string.variant_a_warn_kicker),
                VariantAUi.WARN_YELLOW_TEXT);
        kickerRow.addView(kicker);
        inner.addView(kickerRow);

        TextView title = VariantAUi.text(activity,
                activity.getString(R.string.variant_a_warn_title), 54f,
                VariantAUi.CREAM, VariantAUi.WEIGHT_BOLD);
        title.setTypeface(VariantAUi.typeface(activity, VariantAUi.WEIGHT_BOLD));
        title.setLetterSpacing(-0.04f);
        title.setShadowLayer(VariantAUi.dpF(activity, 1.5f), VariantAUi.dpF(activity, 4f),
                VariantAUi.dpF(activity, 4f), VariantAUi.WARN_INK);
        LinearLayout.LayoutParams titleLp = VariantAUi.lpMatchWrap(activity, 6);
        inner.addView(title, titleLp);

        String bodyText = activity.getString(bodyRes);
        TextView body = VariantAUi.text(activity,
                highlighted(activity, bodyText, highlights), 19f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD);
        body.setLineSpacing(VariantAUi.dpF(activity, 3f), 1.08f);
        LinearLayout.LayoutParams bodyLp = VariantAUi.lpMatchWrap(activity, 10);
        inner.addView(body, bodyLp);

        for (int riskRes : risks) {
            LinearLayout row = VariantAUi.horizontal(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(VariantAUi.dp(activity, 10), VariantAUi.dp(activity, 9),
                    VariantAUi.dp(activity, 10), VariantAUi.dp(activity, 9));
            row.setBackground(VariantAUi.roundedStroke(activity, 0x33151410,
                    0x4DFFF8EC, 1f, 12f));
            View ri = VariantAUi.icon(activity, R.drawable.variant_a_ic_warning,
                    VariantAUi.WARN_YELLOW_TEXT, 16);
            LinearLayout.LayoutParams riLp = new LinearLayout.LayoutParams(
                    VariantAUi.dp(activity, 16), VariantAUi.dp(activity, 16));
            riLp.rightMargin = VariantAUi.dp(activity, 8);
            row.addView(ri, riLp);
            row.addView(VariantAUi.text(activity, activity.getString(riskRes), 12.5f,
                    VariantAUi.CREAM, VariantAUi.WEIGHT_MEDIUM));
            LinearLayout.LayoutParams rowLp = VariantAUi.lpMatchWrap(activity, 6);
            inner.addView(row, rowLp);
        }
        root.addView(middle);

        LinearLayout actions = VariantAUi.vertical(activity);
        actions.setBackgroundColor(VariantAUi.WARN_INK);
        actions.setPadding(VariantAUi.dp(activity, 20), VariantAUi.dp(activity, 12),
                VariantAUi.dp(activity, 20), VariantAUi.dp(activity, 20));
        final VariantATactileButton keep = VariantAUi.paperFullButton(activity,
                activity.getString(R.string.variant_a_warn_keep));
        keep.setLayoutParams(VariantAUi.lpMatchWrap(activity, 0));
        actions.addView(keep);
        final VariantATactileButton confirm = VariantAUi.ghostDarkButton(activity,
                activity.getString(confirmRes));
        LinearLayout.LayoutParams confirmLp = VariantAUi.lpMatchWrap(activity, 10);
        actions.addView(confirm, confirmLp);
        root.addView(actions);
        root.addView(new HazardStripesView(activity), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantAUi.dp(activity, 16)));

        final boolean[] settled = {false};
        Runnable cancel = () -> {
            if (settled[0]) return;
            settled[0] = true;
            logWarning(warning, "cancel");
            if (onCancel != null) onCancel.run();
            warningDialog.dismiss();
        };
        Runnable confirmed = () -> {
            if (settled[0]) return;
            settled[0] = true;
            logWarning(warning, "confirm");
            if (onConfirm != null) onConfirm.run();
            warningDialog.dismiss();
        };
        keep.setOnClickListener(v -> cancel.run());
        confirm.setOnClickListener(v -> confirmed.run());
        warningDialog.setOnCancelListener(d -> cancel.run());

        warningDialog.setContentView(root);
        warningDialog.show();
        Window window = warningDialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    VariantAUi.WARN_RED));
            window.setStatusBarColor(VariantAUi.WARN_RED);
            window.setNavigationBarColor(VariantAUi.WARN_INK);
        }
        warningDialog.setOnDismissListener(d -> restoreSystemBars(activity));
    }

    private static void restoreSystemBars(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        Window window = activity.getWindow();
        if (window == null) return;
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        int lightFlags = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.view.WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(VariantAUi.DARK ? 0 : lightFlags, lightFlags);
            }
        } else {
            int flags = window.getDecorView().getSystemUiVisibility();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags = VariantAUi.DARK ? (flags & ~android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)
                        : (flags | android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags = VariantAUi.DARK
                        ? (flags & ~android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
                        : (flags | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private static CharSequence highlighted(Context context, String body, String[] parts) {
        SpannableString span = new SpannableString(body);
        if (parts != null) {
            for (String part : parts) {
                if (part == null || part.isEmpty()) continue;
                int from = 0;
                while (from < body.length()) {
                    int at = body.indexOf(part, from);
                    if (at < 0) break;
                    int end = at + part.length();
                    span.setSpan(new BackgroundColorSpan(VariantAUi.WARN_INK),
                            at, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    span.setSpan(new ForegroundColorSpan(VariantAUi.WARN_YELLOW_TEXT),
                            at, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    span.setSpan(new StyleSpan(Typeface.BOLD), at, end,
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    from = end;
                }
            }
        }
        return span;
    }

    private static void logWarning(DebugLogSharePolicy.Warning warning, String result) {
        String kind;
        switch (warning) {
            case UNENCRYPTED: kind = "unencrypted"; break;
            case UNREDACTED: kind = "unredacted"; break;
            case UNENCRYPTED_AND_UNREDACTED: kind = "both"; break;
            default: return;
        }
        if (DebugLog.isEnabled()) {
            DebugLog.i(TAG, "ev=variant.a.share.warning kind=" + kind + " result=" + result);
        }
        DebugMetrics.increment("variant.a.share.warning." + result);
    }

    private static final class HazardStripesView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float stripe;

        HazardStripesView(Context context) {
            super(context);
            stripe = VariantAUi.dpF(context, 11f);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            paint.setColor(VariantAUi.WARN_INK);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setColor(VariantAUi.WARN_YELLOW);
            float period = stripe * 2f;
            for (float x = -h; x < w + h; x += period) {
                android.graphics.Path p = new android.graphics.Path();
                p.moveTo(x, h);
                p.lineTo(x + h, 0);
                p.lineTo(x + h + stripe, 0);
                p.lineTo(x + stripe, h);
                p.close();
                canvas.drawPath(p, paint);
            }
        }
    }
}
