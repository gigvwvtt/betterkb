package ru.betterkb.mobile.settings.dictionary;

import android.net.Uri;
import android.text.format.Formatter;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.engine.PrivateFrequencyPack;
import ru.betterkb.mobile.engine.PrivateFrequencyPackStore;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/**
 * Dedicated settings page for a user-provided local frequency list. The file is
 * read through the system picker, validated strictly, stored in app-private
 * storage beside the staged public data and activated by reloading the engine.
 */
public final class DictionaryPrivatePackSection extends SettingsSection {
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "betterkb-private-pack");
        t.setDaemon(true);
        return t;
    });
    private boolean busy;
    private String feedback = "";
    private boolean feedbackError;
    private String feedbackLang = "";

    public DictionaryPrivatePackSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    void destroy() {
        worker.shutdownNow();
    }

    LinearLayout build() {
        LinearLayout page = standardPage(R.string.variant_final_private_pack_title,
                R.string.variant_final_private_pack_sub);
        String lang = normalizedLanguage();
        String code = displayCode(lang);
        boolean privateProfile = privateProfile();
        File dataDir = PrivateFrequencyPackStore.dataDir(ctx.getFilesDir());
        PrivateFrequencyPackStore.Info info = PrivateFrequencyPackStore.read(dataDir, lang);

        MaterialCardView aboutCard = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout aboutCol = ui.column();
        aboutCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        aboutCol.addView(ui.label(getString(R.string.variant_final_private_pack_about_section),
                11.5f, palette.accentText));
        TextView aboutText = ui.body(getString(R.string.variant_final_private_pack_about),
                13f, palette.ink);
        aboutText.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams aboutTextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aboutTextLp.topMargin = dp(6f);
        aboutCol.addView(aboutText, aboutTextLp);
        aboutCard.addView(aboutCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, aboutCard, 6f);

        addSection(content, getString(R.string.variant_final_private_pack_status_section));
        MaterialCardView statusCard = ui.card(palette.card, palette.line, 18f);
        LinearLayout statusCol = ui.column();
        statusCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        statusCol.addView(ui.body(getString(R.string.variant_final_private_pack_lang_status,
                languageName(lang)), 12.5f, palette.muted));
        TextView statusTitle = ui.heading(getString(info.installed
                ? R.string.variant_final_private_pack_installed_title
                : R.string.variant_final_private_pack_not_installed_title), 17f, palette.ink);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(6f);
        statusCol.addView(statusTitle, titleLp);
        String size = Formatter.formatShortFileSize(ctx, info.bytes);
        String detail = info.installed
                ? (info.words > 0
                        ? getString(R.string.variant_final_private_pack_installed_detail,
                                info.words, size)
                        : getString(R.string.variant_final_private_pack_installed_detail_unknown,
                                size))
                : getString(R.string.variant_final_private_pack_not_installed_detail,
                        languageName(lang));
        TextView detailView = ui.body(detail, 13f, palette.muted);
        detailView.setLineSpacing(0f, 1.16f);
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        detailLp.topMargin = dp(6f);
        statusCol.addView(detailView, detailLp);
        if (privateProfile) {
            TextView blocked = ui.body(getString(R.string.variant_final_private_pack_private_profile),
                    12.5f, palette.warn);
            LinearLayout.LayoutParams blockedLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blockedLp.topMargin = dp(8f);
            statusCol.addView(blocked, blockedLp);
        }
        if (busy) {
            TextView working = ui.body(getString(R.string.variant_final_private_pack_busy),
                    12.5f, palette.accentText);
            LinearLayout.LayoutParams workingLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            workingLp.topMargin = dp(8f);
            statusCol.addView(working, workingLp);
        }
        boolean actionsEnabled = !busy && !privateProfile;
        MaterialButton choose = ui.button(getString(info.installed
                ? R.string.variant_final_private_pack_replace_button
                : R.string.variant_final_private_pack_import_button),
                SettingsUiKit.BUTTON_PRIMARY);
        choose.setMinimumHeight(dp(48f));
        choose.setEnabled(actionsEnabled);
        choose.setOnClickListener(v -> pickFile());
        LinearLayout.LayoutParams chooseLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        chooseLp.topMargin = dp(14f);
        statusCol.addView(choose, chooseLp);
        if (info.installed) {
            MaterialButton remove = ui.button(
                    getString(R.string.variant_final_private_pack_remove_button),
                    SettingsUiKit.BUTTON_OUTLINED);
            remove.setMinimumHeight(dp(46f));
            remove.setEnabled(actionsEnabled);
            remove.setOnClickListener(v -> confirmRemove());
            LinearLayout.LayoutParams removeLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46f));
            removeLp.topMargin = dp(8f);
            statusCol.addView(remove, removeLp);
        }
        statusCard.addView(statusCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, statusCard, 0f);

        if (!feedback.isEmpty() && lang.equals(feedbackLang)) {
            MaterialCardView resultCard = ui.card(
                    feedbackError ? palette.warnSoft : palette.tealSoft, palette.line, 18f);
            LinearLayout resultCol = ui.column();
            resultCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
            resultCol.addView(ui.label(
                    getString(R.string.variant_final_private_pack_feedback_section), 11.5f,
                    feedbackError ? palette.warn : palette.teal));
            TextView resultText = ui.body(feedback, 13f, palette.ink);
            resultText.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams resultLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            resultLp.topMargin = dp(6f);
            resultCol.addView(resultText, resultLp);
            resultCard.addView(resultCol, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(content, resultCard, 10f);
            anchor("private_pack_result", resultCard);
        }

        addSection(content, getString(R.string.variant_final_private_pack_format_section));
        MaterialCardView formatCard = ui.card(palette.card, palette.line, 18f);
        LinearLayout formatCol = ui.column();
        formatCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        TextView formatText = ui.body(getString(R.string.variant_final_private_pack_format),
                13f, palette.ink);
        formatText.setLineSpacing(0f, 1.18f);
        formatCol.addView(formatText);
        formatCard.addView(formatCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, formatCard, 0f);

        anchor("private_pack_lang_" + code, statusCard);
        return page;
    }

    private String normalizedLanguage() {
        return PrivateFrequencyPack.normalizeLanguage(engine.lang());
    }

    private static String displayCode(String lang) {
        return PrivateFrequencyPack.displayCode(lang);
    }

    private String languageName(String lang) {
        return getString("en".equals(lang) ? R.string.variant_final_lang_en
                : R.string.variant_final_lang_ru);
    }

    private boolean privateProfile() {
        return EngineHolder.activeResolution(ctx).isPrivate();
    }

    private void pickFile() {
        if (busy || isFinishing() || isDestroyed()) return;
        String code = displayCode(normalizedLanguage());
        if (privateProfile()) {
            trace("private_pack.pick", "gate=picker lang=" + code
                    + " result=rejected reason=private_profile");
            return;
        }
        boolean launched = host.pickPrivatePackFile();
        if (launched) {
            trace("private_pack.pick", "gate=picker lang=" + code + " result=opened");
        } else {
            trace("private_pack.pick", "gate=picker lang=" + code
                    + " result=failed reason=launcher_unavailable");
            showFeedback(getString(R.string.variant_final_private_pack_pick_failed), true);
        }
    }

    void onCancelled() {
        if (isFinishing() || isDestroyed()) return;
        String code = displayCode(normalizedLanguage());
        trace("private_pack.pick", "gate=picker lang=" + code
                + " result=cancelled reason=user_cancel");
    }

    void onPicked(Uri uri) {
        if (uri == null) {
            onCancelled();
            return;
        }
        if (busy || isFinishing() || isDestroyed()) return;
        final String lang = normalizedLanguage();
        final String code = displayCode(lang);
        if (privateProfile()) {
            trace("private_pack.pick", "gate=picker lang=" + code
                    + " result=rejected reason=private_profile");
            return;
        }
        trace("private_pack.pick", "gate=picker lang=" + code + " result=selected");
        startBusy("private_pack.busy");
        final long started = telemetry.startNanos();
        try {
            worker.execute(() -> {
                PrivateFrequencyPack.ReadResult read;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    read = in == null
                            ? PrivateFrequencyPack.readError("null_stream")
                            : PrivateFrequencyPack.read(in, lang);
                } catch (IOException | RuntimeException ex) {
                    read = PrivateFrequencyPack.readError(ex.getClass().getSimpleName());
                }
                if (!read.result.ok() || read.data == null) {
                    final PrivateFrequencyPack.Result rejected = read.result;
                    mainHandler.post(() -> completeRejected(lang, rejected, started));
                    return;
                }
                final byte[] data = read.data;
                final PrivateFrequencyPack.Result validation = read.result;
                final String sha = PrivateFrequencyPack.sha256(data);
                final PrivateFrequencyPackStore.Previous previous;
                try {
                    File dataDir = PrivateFrequencyPackStore.dataDir(ctx.getFilesDir());
                    previous = PrivateFrequencyPackStore.install(dataDir, lang, data,
                            validation, sha);
                } catch (IOException | RuntimeException ex) {
                    final String detail = ex.getClass().getSimpleName();
                    mainHandler.post(() -> completeStoreFailure(lang, validation, sha, detail,
                            started));
                    return;
                }
                mainHandler.post(() -> completeImported(lang, validation, sha, previous,
                        started));
            });
        } catch (RuntimeException ex) {
            busy = false;
            trace("private_pack.import", "gate=read lang=" + code
                    + " result=failed reason=worker_rejected");
            showFeedback(getString(R.string.variant_final_private_pack_error_read), true);
        }
    }

    private void confirmRemove() {
        if (busy || isFinishing() || isDestroyed()) return;
        String code = displayCode(normalizedLanguage());
        if (privateProfile()) {
            trace("private_pack.remove", "gate=remove lang=" + code
                    + " result=rejected reason=private_profile");
            return;
        }
        showConfirmDialog(getString(R.string.variant_final_private_pack_confirm_remove_title),
                getString(R.string.variant_final_private_pack_confirm_remove_message),
                getString(R.string.variant_final_private_pack_confirm_remove_ok), true,
                this::removeNow);
    }

    private void removeNow() {
        if (busy || isFinishing() || isDestroyed()) return;
        final String lang = normalizedLanguage();
        if (privateProfile()) return;
        startBusy("private_pack.busy");
        final long started = telemetry.startNanos();
        try {
            worker.execute(() -> {
                final PrivateFrequencyPackStore.Previous previous;
                try {
                    File dataDir = PrivateFrequencyPackStore.dataDir(ctx.getFilesDir());
                    previous = PrivateFrequencyPackStore.remove(dataDir, lang);
                } catch (IOException | RuntimeException ex) {
                    final String detail = ex.getClass().getSimpleName();
                    mainHandler.post(() -> completeRemoveStoreFailure(lang, detail, started));
                    return;
                }
                mainHandler.post(() -> completeRemoved(lang, previous, started));
            });
        } catch (RuntimeException ex) {
            busy = false;
            trace("private_pack.remove", "gate=remove lang=" + displayCode(lang)
                    + " result=failed reason=worker_rejected");
            showFeedback(getString(R.string.variant_final_private_pack_failed_remove), true);
        }
    }

    private void startBusy(String reason) {
        busy = true;
        feedback = "";
        if (!isFinishing() && !isDestroyed() && currentScreen() == Screen.PRIVATE_PACK) {
            render(reason);
        }
    }

    private void completeRejected(String lang, PrivateFrequencyPack.Result result, long started) {
        if (isFinishing() || isDestroyed()) {
            busy = false;
            return;
        }
        String fields = "gate=validate lang=" + displayCode(lang)
                + " result=rejected reason=" + result.status.code
                + " bytes=" + result.bytes + " line=" + result.line;
        if (!result.detail.isEmpty()) fields += " detail=" + result.detail;
        telemetry.timed("private_pack.import", fields, started);
        showFeedback(errorMessage(result), true);
    }

    private void completeStoreFailure(String lang, PrivateFrequencyPack.Result validation,
            String sha, String detail, long started) {
        if (isFinishing() || isDestroyed()) {
            busy = false;
            return;
        }
        telemetry.timed("private_pack.import", "gate=store lang=" + displayCode(lang)
                + " result=failed reason=io_error bytes=" + validation.bytes
                + " words=" + validation.words + " sha256=" + sha + " detail=" + detail,
                started);
        showFeedback(getString(R.string.variant_final_private_pack_error_storage), true);
    }

    private void completeImported(String lang, PrivateFrequencyPack.Result validation, String sha,
            PrivateFrequencyPackStore.Previous previous, long started) {
        if (isFinishing() || isDestroyed()) {
            busy = false;
            return;
        }
        final String code = displayCode(lang);
        telemetry.timed("private_pack.import", "gate=store lang=" + code
                + " result=ok bytes=" + validation.bytes + " words=" + validation.words
                + " sha256=" + sha, started);
        long applyStart = telemetry.startNanos();
        boolean applied = false;
        try {
            applied = engine.reloadData();
        } catch (Throwable ex) {
            applied = false;
        }
        if (applied) {
            telemetry.timed("private_pack.apply", "gate=reload lang=" + code + " result=ok",
                    applyStart);
            busy = false;
            notifyService();
            showFeedback(getString(R.string.variant_final_private_pack_success_import, code,
                    validation.words), false);
            return;
        }
        telemetry.timed("private_pack.apply", "gate=reload lang=" + code
                + " result=failed reason=engine_reload", applyStart);
        final long rollbackStart = telemetry.startNanos();
        try {
            worker.execute(() -> {
                boolean restored;
                try {
                    previous.restore();
                    restored = true;
                } catch (IOException | RuntimeException ex) {
                    restored = false;
                }
                final boolean result = restored;
                mainHandler.post(() -> completeImportRollback(lang, result, rollbackStart));
            });
        } catch (RuntimeException ex) {
            completeImportRollback(lang, false, rollbackStart);
        }
    }

    private void completeImportRollback(String lang, boolean restored, long rollbackStart) {
        if (isFinishing() || isDestroyed()) {
            busy = false;
            return;
        }
        telemetry.timed("private_pack.apply", "gate=rollback lang=" + displayCode(lang)
                + " result=" + (restored ? "ok" : "failed") + " reason="
                + (restored ? "restored" : "restore_failed"), rollbackStart);
        showFeedback(getString(restored
                ? R.string.variant_final_private_pack_failed_apply
                : R.string.variant_final_private_pack_failed_rollback), true);
    }

    private void completeRemoveStoreFailure(String lang, String detail, long started) {
        if (isFinishing() || isDestroyed()) {
            busy = false;
            return;
        }
        telemetry.timed("private_pack.remove", "gate=remove lang=" + displayCode(lang)
                + " result=failed reason=io_error detail=" + detail, started);
        showFeedback(getString(R.string.variant_final_private_pack_failed_remove), true);
    }

    private void completeRemoved(String lang, PrivateFrequencyPackStore.Previous previous,
            long started) {
        if (isFinishing() || isDestroyed()) {
            busy = false;
            return;
        }
        final String code = displayCode(lang);
        telemetry.timed("private_pack.remove", "gate=remove lang=" + code + " result=ok",
                started);
        long applyStart = telemetry.startNanos();
        boolean applied = false;
        try {
            applied = engine.reloadData();
        } catch (Throwable ex) {
            applied = false;
        }
        if (applied) {
            telemetry.timed("private_pack.apply", "gate=reload lang=" + code + " result=ok",
                    applyStart);
            busy = false;
            notifyService();
            showFeedback(getString(R.string.variant_final_private_pack_success_remove), false);
            return;
        }
        telemetry.timed("private_pack.apply", "gate=reload lang=" + code
                + " result=failed reason=engine_reload", applyStart);
        final long rollbackStart = telemetry.startNanos();
        try {
            worker.execute(() -> {
                boolean restored;
                try {
                    previous.restore();
                    restored = true;
                } catch (IOException | RuntimeException ex) {
                    restored = false;
                }
                final boolean result = restored;
                mainHandler.post(() -> completeRemoveRollback(lang, result, rollbackStart));
            });
        } catch (RuntimeException ex) {
            completeRemoveRollback(lang, false, rollbackStart);
        }
    }

    private void completeRemoveRollback(String lang, boolean restored, long rollbackStart) {
        if (isFinishing() || isDestroyed()) {
            busy = false;
            return;
        }
        telemetry.timed("private_pack.apply", "gate=rollback lang=" + displayCode(lang)
                + " result=" + (restored ? "ok" : "failed") + " reason="
                + (restored ? "restored" : "restore_failed"), rollbackStart);
        showFeedback(getString(restored
                ? R.string.variant_final_private_pack_failed_remove
                : R.string.variant_final_private_pack_failed_restore_after_remove), true);
    }

    private void showFeedback(String text, boolean error) {
        busy = false;
        feedback = text == null ? "" : text;
        feedbackError = error;
        feedbackLang = normalizedLanguage();
        if (isFinishing() || isDestroyed()) return;
        if (currentScreen() == Screen.PRIVATE_PACK) render("private_pack.result");
        toast(feedback);
    }

    private String errorMessage(PrivateFrequencyPack.Result result) {
        switch (result.status) {
            case EMPTY:
                return getString(R.string.variant_final_private_pack_error_empty);
            case TOO_LARGE:
                return getString(R.string.variant_final_private_pack_error_too_large);
            case NOT_TEXT:
                return getString(R.string.variant_final_private_pack_error_not_text);
            case UNSUPPORTED_ZIP:
                return getString(R.string.variant_final_private_pack_error_zip);
            case UNSUPPORTED_BINARY:
                return getString(R.string.variant_final_private_pack_error_binary);
            case INVALID_FORMAT:
                return getString(R.string.variant_final_private_pack_error_format,
                        Math.max(1, result.line));
            case WRONG_LANGUAGE:
                return getString(R.string.variant_final_private_pack_error_wrong_language,
                        displayCode(normalizedLanguage()));
            case NO_WORDS:
                return getString(R.string.variant_final_private_pack_error_no_words);
            case READ_ERROR:
            default:
                return getString(R.string.variant_final_private_pack_error_read);
        }
    }
}
