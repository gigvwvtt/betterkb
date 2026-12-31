package ru.betterkb.mobile.logging;

import android.content.Context;

import ru.betterkb.mobile.BuildConfig;

import java.io.File;

/**
 * Debug-build-only export of private log files and metrics into the app's
 * external files directory (`Android/data/ru.betterkb.mobile/files/debug-logs`)
 * so `adb pull` works without `run-as`. Release builds return null and touch
 * nothing.
 */
public final class DebugLogExport {
    public static final String EXPORT_DIR = "debug-logs";

    private DebugLogExport() {}

    public static File export(Context context) {
        return export(context, "");
    }

    public static File export(Context context, String coreMetricsText) {
        if (!BuildConfig.DEBUG || context == null) return null;
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        try {
            DebugLog.flush(1000L);
            File base = app.getExternalFilesDir(null);
            if (base == null) base = app.getFilesDir();
            if (base == null) return null;
            File logs = new File(app.getFilesDir(), "logs");
            File dest = new File(base, EXPORT_DIR);
            String metrics = DebugMetrics.snapshotText();
            DebugLogExportCopier.Result result =
                    DebugLogExportCopier.copy(logs, dest, metrics, coreMetricsText);
            return result.ok ? result.directory : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
