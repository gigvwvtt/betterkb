package ru.betterkb.mobile;

import android.content.Context;

import java.io.File;

/** Port of WavePrivacy.java: delete leftover analytics/Firebase/Amplitude tracker files. */
public final class Privacy {
    public static final String[] TRACKER_FILES = {
            "stats",
            "com.amplitude.api",
            "com.amplitude.api-journal",
            "google_app_measurement.db",
            "google_app_measurement.db-journal",
            "google_app_measurement_local.db",
            "google_app_measurement_local.db-journal",
            "com.google.android.datatransport.events",
            "com.google.android.datatransport.events-journal",
            ".com.google.firebase.crashlytics",
            ".com.google.firebase.crashlytics.files.v1",
            ".com.google.firebase.crashlytics.files.v2",
            "generatefid.lock",
            "com.google.android.gms.measurement.prefs.xml",
            "com.google.firebase.crashlytics.xml",
            "com.google.firebase.messaging.xml",
            "com.google.firebase.remoteconfig_legacy_settings.xml",
            "FirebaseHeartBeat.xml",
            "amplitude-android.xml",
            "com.amazonaws.android.auth.xml",
            "CognitoIdentityProviderCache.xml",
    };
    public static final String[] TRACKER_PREFIXES = {
            "PersistedInstallation.",
            "frc_",
            "FirebaseAppHeartBeat",
            "com.google.firebase.",
            "com.google.android.gms.appid",
            "com.amplitude.",
            "com.amazonaws.",
    };

    private Privacy() {}

    public static boolean isTrackerFile(String name) {
        if (name == null) return false;
        for (String f : TRACKER_FILES) {
            if (f.equals(name)) return true;
        }
        for (String p : TRACKER_PREFIXES) {
            if (name.startsWith(p)) return true;
        }
        return false;
    }

    public static void cleanup(Context context) {
        try {
            File[] roots = {
                    context.getFilesDir(),
                    context.getCacheDir(),
                    context.getNoBackupFilesDir(),
                    context.getExternalFilesDir(null),
                    new File(context.getApplicationInfo().dataDir, "shared_prefs"),
            };
            for (File root : roots) {
                if (root != null) cleanTree(root, 0);
            }
        } catch (Exception ignored) {
        }
    }

    private static void cleanTree(File dir, int depth) {
        if (dir == null || depth > 4) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File f : children) {
            if (isTrackerFile(f.getName())) {
                deleteTree(f);
            } else if (f.isDirectory()) {
                cleanTree(f, depth + 1);
            }
        }
    }

    private static void deleteTree(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteTree(c);
            }
        }
        try {
            f.delete();
        } catch (Exception ignored) {
        }
    }
}
