package ru.betterkb.mobile.engine;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Copies the bundled public betterkb engine data from APK assets to app storage. */
public final class EngineData {
    static final String MARKER = ".version";
    static final String PUBLIC_DIR = "engine-data";
    static final String[] LEGACY_FILES = {
            "ru_swipe_frequency.txt",
            "en_50k.txt",
            "ru_next_words.bin",
            "en_nwpv3.idx",
            "fleksy-emojis.json",
            "extensions.json",
            "chameleon.json",
    };
    static final String[] LEGACY_DIRS = {"jet", "ml"};
    static final String[] FILES = {
            "ru_frequency.txt",
            "en_frequency.txt",
            "emoji_rules.tsv",
            "emoji_keywords.tsv",
            "themes.tsv",
            "chameleon.tsv",
            "extensions.tsv",
            "ru_engine_junk.txt",
            "languages.tsv",
            "lang_packs.txt",
            "open_morphology/ru_rules.tsv",
            "open_morphology/ru_lexicon.bin",
            "open_morphology/en_rules.tsv",
            "open_morphology/en_lexicon.bin",
            "open_morphology/en_irregular.tsv",
            "open_morphology/en_contractions.tsv",
            "q6_ru.bin",
            "q6_en.bin",
    };

    private EngineData() {
    }

    public static synchronized String ensure(Context context) {
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        File dir = new File(app.getFilesDir(), PUBLIC_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("cannot create " + dir);
        }
        long stamp = 0L;
        try {
            stamp = app.getPackageManager()
                    .getPackageInfo(app.getPackageName(), 0).lastUpdateTime;
        } catch (Exception ignored) {
        }
        String version = app.getPackageName() + ":" + stamp;
        if (dataCurrent(dir, version)) return dir.getAbsolutePath();
        removeLegacyData(dir);

        for (String name : FILES) {
            File out = new File(dir, name);
            File parent = out.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IllegalStateException("cannot create " + parent);
            }
            File tmp = new File(dir, name + ".tmp");
            try (InputStream in = app.getAssets().open("data/" + name);
                 OutputStream os = new FileOutputStream(tmp)) {
                copy(in, os);
            } catch (IOException e) {
                throw new IllegalStateException("cannot extract engine data: " + name, e);
            }
            if (!tmp.renameTo(out)) {
                try (InputStream in = app.getAssets().open("data/" + name);
                     OutputStream os = new FileOutputStream(out)) {
                    copy(in, os);
                } catch (IOException e) {
                    throw new IllegalStateException("cannot extract engine data: " + name, e);
                }
                if (!tmp.delete()) tmp.deleteOnExit();
            }
        }
        try (FileOutputStream os = new FileOutputStream(new File(dir, MARKER))) {
            os.write(version.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
        return dir.getAbsolutePath();
    }

    private static void removeLegacyData(File dir) {
        for (String name : LEGACY_FILES) {
            File f = new File(dir, name);
            if (f.isFile()) {
                if (!f.delete()) f.deleteOnExit();
            }
        }
        for (String name : LEGACY_DIRS) {
            deleteTree(new File(dir, name));
        }
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) deleteTree(child);
        }
        if (!file.delete()) file.deleteOnExit();
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[64 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
    }

    /** True when the marker matches this version and all public files are non-empty. */
    static boolean dataCurrent(File dir, String version) {
        File marker = new File(dir, MARKER);
        boolean current = false;
        if (marker.isFile()) {
            try {
                byte[] mb = java.nio.file.Files.readAllBytes(marker.toPath());
                current = version.equals(new String(mb, java.nio.charset.StandardCharsets.UTF_8));
            } catch (IOException ignored) {
            }
        }
        if (!current) return false;
        for (String name : FILES) {
            File f = new File(dir, name);
            if (!f.isFile() || f.length() <= 0) return false;
        }
        return true;
    }
}
