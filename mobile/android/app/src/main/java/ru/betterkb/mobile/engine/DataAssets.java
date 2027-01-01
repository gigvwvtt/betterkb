package ru.betterkb.mobile.engine;

import android.content.Context;
import android.graphics.Typeface;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;

/** Opens Java-layer data assets from the active profile (private dir or APK assets). */
public final class DataAssets {
    private DataAssets() {
    }

    private static File privateFile(Context context, String relative) {
        DataProfile.Resolution resolution = EngineHolder.activeResolution(context);
        if (!resolution.isPrivate() || resolution.privateDir.isEmpty()) return null;
        File file = new File(resolution.privateDir, relative);
        return file.isFile() ? file : null;
    }

    public static InputStream open(Context context, String relative) throws IOException {
        File file = privateFile(context, relative);
        if (file != null) return new FileInputStream(file);
        return context.getAssets().open("data/" + relative);
    }

    public static String readText(Context context, String relative) {
        try (InputStream in = open(context, relative);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder out = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) out.append(line).append('\n');
            return out.toString();
        } catch (Exception ex) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("exception.asset_load");
                DebugLog.w("betterkb.assets", "ev=asset.load_failed file=" + relative, ex);
            }
            return "";
        }
    }

    public static Typeface loadTypeface(Context context, String relative, Typeface fallback) {
        File file = privateFile(context, relative);
        if (file != null) {
            try {
                return Typeface.createFromFile(file);
            } catch (RuntimeException ex) {
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("exception.font_load");
                    DebugLog.w("betterkb.assets", "ev=asset.font_failed file=" + relative, ex);
                }
            }
        }
        try {
            return Typeface.createFromAsset(context.getAssets(), "data/" + relative);
        } catch (RuntimeException ex) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("exception.font_load");
                DebugLog.w("betterkb.assets", "ev=asset.font_failed file=" + relative, ex);
            }
            return fallback;
        }
    }
}
