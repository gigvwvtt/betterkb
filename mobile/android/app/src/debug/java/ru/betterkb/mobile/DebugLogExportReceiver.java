package ru.betterkb.mobile;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.logging.DebugLogExport;

import java.io.File;

/**
 * Debug-only broadcast entry point:
 *   adb shell am broadcast -a ru.betterkb.mobile.action.EXPORT_DEBUG_LOGS -p ru.betterkb.mobile
 * Copies the current log files and metrics into the app external files dir.
 * Excluded from release builds by the debug manifest.
 */
public final class DebugLogExportReceiver extends BroadcastReceiver {
    public static final String ACTION = "ru.betterkb.mobile.action.EXPORT_DEBUG_LOGS";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        String coreMetrics = "";
        Engine engine = EngineHolder.peek();
        if (engine != null) coreMetrics = engine.metricsSnapshot();
        File exported = DebugLogExport.export(context, coreMetrics);
        if (exported != null) {
            Log.i("betterkb.perf", "debug.export path=" + exported.getAbsolutePath());
            setResultData(exported.getAbsolutePath());
        } else {
            Log.w("betterkb.perf", "debug.export failed");
            setResultData("");
        }
    }
}
