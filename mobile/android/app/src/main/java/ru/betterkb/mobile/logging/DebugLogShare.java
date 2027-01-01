package ru.betterkb.mobile.logging;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;

import java.io.File;

/**
 * Debug-build-only log share flow: flush private logs, build a bounded zip
 * (optionally redacted and/or encrypted), then launch the Android share
 * chooser with a FileProvider URI. Every failure is reported as a result and
 * logged without passphrase or raw typed content.
 */
public final class DebugLogShare {
    public static final String PROVIDER_SUFFIX = ".debuglogs";
    public static final String SHARE_DIR = "log-share";
    public static final String MIME_ZIP = "application/zip";
    public static final String MIME_ENCRYPTED = "application/octet-stream";

    public static final class Result {
        public final boolean ok;
        public final String error;
        public final File file;
        public final int logFiles;
        public final long bytes;
        public final boolean redacted;
        public final boolean encrypted;

        Result(boolean ok, String error, File file, int logFiles, long bytes,
               boolean redacted, boolean encrypted) {
            this.ok = ok;
            this.error = error;
            this.file = file;
            this.logFiles = logFiles;
            this.bytes = bytes;
            this.redacted = redacted;
            this.encrypted = encrypted;
        }
    }

    public static final class LaunchResult {
        public final boolean ok;
        public final String error;

        LaunchResult(boolean ok, String error) {
            this.ok = ok;
            this.error = error;
        }
    }

    private DebugLogShare() {}

    public static boolean isAvailable() {
        return BuildConfig.DEBUG;
    }

    public static Result prepare(Context context, String coreMetrics, boolean redact,
                                 boolean encrypt, char[] passphrase) {
        if (!BuildConfig.DEBUG) return fail("disabled", redact, encrypt);
        if (context == null) return fail("no_context", redact, encrypt);
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        if (encrypt && (passphrase == null || passphrase.length == 0)) {
            return fail("empty_passphrase", redact, encrypt);
        }
        if (DebugLog.isEnabled()) DebugMetrics.increment("share.attempt");
        try {
            DebugLog.flush(1000L);
            File filesDir = app.getFilesDir();
            File cacheDir = app.getCacheDir();
            if (filesDir == null || cacheDir == null) return fail("no_storage", redact, encrypt);
            File logsDir = new File(filesDir, "logs");
            File outDir = new File(cacheDir, SHARE_DIR);
            DebugLogArchiveBuilder.Result built = DebugLogArchiveBuilder.build(
                    logsDir, DebugMetrics.snapshotText(), coreMetrics, outDir, null,
                    System.currentTimeMillis(), redact, encrypt, passphrase);
            if (!built.ok || built.file == null) {
                return fail(built.error == null ? "build_failed" : built.error, redact, encrypt);
            }
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("share.ok");
                if (redact) DebugMetrics.increment("share.redacted");
                if (encrypt) DebugMetrics.increment("share.encrypted");
                DebugMetrics.observe("share.bytes", built.bytes);
                DebugMetrics.observe("share.files", built.logFiles);
                DebugLog.i("betterkb.share", "ev=share redacted=" + redact
                        + " encrypted=" + encrypt + " files=" + built.logFiles
                        + " bytes=" + built.bytes + " result=ok");
            }
            return new Result(true, "", built.file, built.logFiles, built.bytes, redact, encrypt);
        } catch (RuntimeException ex) {
            return fail("exception", redact, encrypt);
        }
    }

    public static LaunchResult launch(Context context, Result result) {
        if (!BuildConfig.DEBUG) return launchFail("disabled");
        if (context == null || result == null || result.file == null || !result.file.isFile()) {
            return launchFail("no_file");
        }
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        Uri uri;
        try {
            uri = FileProvider.getUriForFile(app, app.getPackageName() + PROVIDER_SUFFIX, result.file);
        } catch (RuntimeException ex) {
            return launchFail("provider_failed");
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(result.encrypted ? MIME_ENCRYPTED : MIME_ZIP);
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.setClipData(ClipData.newRawUri("betterkb logs", uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(send, app.getString(R.string.debug_share_chooser_title));
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (!(context instanceof Activity)) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            if (context instanceof Activity) context.startActivity(chooser);
            else app.startActivity(chooser);
        } catch (RuntimeException ex) {
            return launchFail("no_share_app");
        }
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("share.launch.ok");
            DebugLog.i("betterkb.share", "ev=share.launch redacted=" + result.redacted
                    + " encrypted=" + result.encrypted + " result=ok");
        }
        return new LaunchResult(true, "");
    }

    private static Result fail(String reason, boolean redact, boolean encrypt) {
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("share.error");
            DebugLog.w("betterkb.share", "ev=share redacted=" + redact
                    + " encrypted=" + encrypt + " result=error reason=" + reason);
        }
        return new Result(false, reason, null, 0, 0L, redact, encrypt);
    }

    private static LaunchResult launchFail(String reason) {
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("share.launch.error");
            DebugLog.w("betterkb.share", "ev=share.launch result=error reason=" + reason);
        }
        return new LaunchResult(false, reason);
    }
}
