package ru.betterkb.mobile.engine;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ru.betterkb.mobile.BuildConfig;

/**
 * Resolves the active engine data profile.
 *
 * Debug builds can choose between the bundled public pack and an owner-supplied
 * private/legacy data directory outside the APK. Release builds always resolve
 * to the public pack and ignore every persisted or intent override.
 */
public final class DataProfile {
    public static final String PUBLIC = "public";
    public static final String PRIVATE = "private";
    public static final String PREF_PROFILE = "data_profile";
    public static final String PREF_PRIVATE_DIR = "private_data_dir";
    public static final String ENV_PROFILE = "BETTERKB_DATA_PROFILE";
    public static final String INTENT_PROFILE = "data_profile";
    public static final String INTENT_PRIVATE_DIR = "private_data_dir";
    public static final String PRIVATE_DIR_NAME = "private-data";

    public static final String SOURCE_RELEASE = "release_forced";
    public static final String SOURCE_INTENT = "intent";
    public static final String SOURCE_ENV = "env";
    public static final String SOURCE_PREF = "pref";
    public static final String SOURCE_DEFAULT = "default";

    public static final String REASON_OK = "ok";
    public static final String REASON_RELEASE = "debug_only";
    public static final String REASON_PRIVATE_DIR_MISSING = "private_dir_missing";
    public static final String REASON_PRIVATE_INCOMPLETE = "private_incomplete";
    public static final String REASON_ENGINE_OPEN_FAILED = "engine_open_failed";
    public static final String REASON_INVALID_REQUESTED = "invalid_requested";

    private static volatile String processOverride;
    private static volatile String processPrivateDir;
    private static volatile String processSource;

    private DataProfile() {
    }

    public static final class Resolution {
        public final String requested;
        public final String active;
        public final String source;
        public final boolean fallback;
        public final String reason;
        public final String detail;
        public final String privateDir;

        public Resolution(String requested, String active, String source, boolean fallback,
                          String reason, String detail, String privateDir) {
            this.requested = safe(requested);
            this.active = safe(active);
            this.source = safe(source);
            this.fallback = fallback;
            this.reason = safe(reason);
            this.detail = safe(detail);
            this.privateDir = safe(privateDir);
        }

        public boolean isPrivate() {
            return PRIVATE.equals(active);
        }

        public Resolution fallbackPublic(String newReason, String newDetail) {
            return new Resolution(requested, PUBLIC, source, true, newReason, newDetail, privateDir);
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    public static String normalize(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if ("public".equals(s) || "public-profile".equals(s)) return PUBLIC;
        if ("private".equals(s) || "legacy".equals(s) || "private/legacy".equals(s)) return PRIVATE;
        return null;
    }

    private static boolean hasNonEmptyFile(File dir, String... names) {
        if (dir == null) return false;
        for (String name : names) {
            File f = new File(dir, name);
            if (f.isFile() && f.length() > 0L) return true;
        }
        return false;
    }

    public static String missingPrivateFiles(File dir) {
        List<String> missing = new ArrayList<>();
        if (!hasNonEmptyFile(dir, "ru_frequency.txt", "ru_swipe_frequency.txt")) {
            missing.add("ru_dictionary");
        }
        if (!hasNonEmptyFile(dir, "en_frequency.txt", "en_50k.txt")) {
            missing.add("en_dictionary");
        }
        return String.join(",", missing);
    }

    /**
     * Pure profile resolution for tests and runtime wiring. Never reads Android
     * globals; callers pass the build debug flag and override values.
     */
    public static Resolution resolve(boolean debug, String prefValue, String envValue,
                                     String processValue, String processSourceValue,
                                     File privateDir) {
        String dirPath = privateDir == null ? "" : privateDir.getAbsolutePath();
        if (!debug) {
            return new Resolution(PUBLIC, PUBLIC, SOURCE_RELEASE, false, REASON_RELEASE, "", dirPath);
        }
        String requested = PUBLIC;
        String source = SOURCE_DEFAULT;
        String procNorm = normalize(processValue);
        if (procNorm != null) {
            requested = procNorm;
            source = processSourceValue == null || processSourceValue.trim().isEmpty()
                    ? SOURCE_INTENT : processSourceValue.trim();
        } else {
            String envNorm = normalize(envValue);
            if (envNorm != null) {
                requested = envNorm;
                source = SOURCE_ENV;
            } else {
                String prefNorm = normalize(prefValue);
                if (prefNorm != null) {
                    requested = prefNorm;
                    source = SOURCE_PREF;
                } else if (prefValue != null && !prefValue.trim().isEmpty()) {
                    return new Resolution(PUBLIC, PUBLIC, SOURCE_DEFAULT, true,
                            REASON_INVALID_REQUESTED, "profile=" + prefValue.trim(), dirPath);
                }
            }
        }
        if (PRIVATE.equals(requested)) {
            if (privateDir == null || !privateDir.isDirectory()) {
                return new Resolution(requested, PUBLIC, source, true,
                        REASON_PRIVATE_DIR_MISSING, "dir=not_found", dirPath);
            }
            String missing = missingPrivateFiles(privateDir);
            if (!missing.isEmpty()) {
                return new Resolution(requested, PUBLIC, source, true,
                        REASON_PRIVATE_INCOMPLETE, "missing=" + missing, dirPath);
            }
            return new Resolution(requested, PRIVATE, source, false, REASON_OK, "", dirPath);
        }
        return new Resolution(requested, PUBLIC, source, false, REASON_OK, "", dirPath);
    }

    public static Resolution resolve(Context context) {
        Context app = application(context);
        SharedPreferences prefs = app.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        return resolve(app, prefs);
    }

    public static Resolution resolve(Context context, SharedPreferences prefs) {
        Context app = application(context);
        String procDir = processPrivateDir;
        File dir = procDir != null && !procDir.trim().isEmpty()
                ? new File(procDir) : privateDirFor(app, prefs, null);
        return resolve(BuildConfig.DEBUG,
                prefs == null ? PUBLIC : prefs.getString(PREF_PROFILE, PUBLIC),
                System.getenv(ENV_PROFILE),
                processOverride,
                processSource,
                dir);
    }

    private static Context application(Context context) {
        Context app = context.getApplicationContext();
        return app != null ? app : context;
    }

    public static File privateDirFor(Context context, SharedPreferences prefs, String overridePath) {
        String raw = overridePath != null ? overridePath.trim() : "";
        if (raw.isEmpty() && prefs != null) {
            raw = prefs.getString(PREF_PRIVATE_DIR, "");
            if (raw == null) raw = "";
            raw = raw.trim();
        }
        if (!raw.isEmpty()) return new File(raw);
        File external = context.getExternalFilesDir(null);
        File base = external != null ? external : context.getFilesDir();
        return new File(base, PRIVATE_DIR_NAME);
    }

    public static void persistRequested(Context context, String requested) {
        if (!BuildConfig.DEBUG) return;
        String normalized = normalize(requested);
        if (normalized == null) return;
        Context app = application(context);
        app.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString(PREF_PROFILE, normalized).apply();
    }

    public static String persistedRequested(Context context) {
        SharedPreferences prefs = application(context)
                .getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        String normalized = normalize(prefs.getString(PREF_PROFILE, PUBLIC));
        return normalized == null ? PUBLIC : normalized;
    }

    public static void clearProcessOverride() {
        processOverride = null;
        processPrivateDir = null;
        processSource = null;
    }

    public static void setProcessOverrideForDebug(String requested, String privateDirPath) {
        if (!BuildConfig.DEBUG) return;
        String normalized = normalize(requested);
        processOverride = normalized;
        processSource = normalized == null ? null : SOURCE_INTENT;
        if (privateDirPath != null && !privateDirPath.trim().isEmpty()) {
            processPrivateDir = privateDirPath.trim();
        }
    }

    /**
     * Applies debug-only intent extras ({@code data_profile} and
     * {@code private_data_dir}, also accepted as URI query parameters). Release
     * builds ignore them.
     */
    public static Resolution applyDebugIntent(Context context, Intent intent) {
        if (!BuildConfig.DEBUG || intent == null) return null;
        Uri data = intent.getData();
        String requested = intent.getStringExtra(INTENT_PROFILE);
        if (requested == null && data != null) requested = data.getQueryParameter("profile");
        String privateDir = intent.getStringExtra(INTENT_PRIVATE_DIR);
        if (privateDir == null && data != null) privateDir = data.getQueryParameter("private_data_dir");
        String normalized = normalize(requested);
        boolean hasDir = privateDir != null && !privateDir.trim().isEmpty();
        if (normalized == null && !hasDir) return null;
        processOverride = normalized;
        processSource = normalized == null ? null : SOURCE_INTENT;
        processPrivateDir = hasDir ? privateDir.trim() : null;
        return resolve(context);
    }
}
