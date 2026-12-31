package ru.betterkb.mobile.engine;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Copies the bundled betterkb engine data from APK assets to app storage. */
public final class EngineData {
    private static final String[] FILES = {
            "ru_swipe_frequency.txt",
            "en_50k.txt",
            "ru_next_words.bin",
            "en_nwpv3.idx",
            "emoji_rules.tsv",
            "emoji_keywords.tsv",
            "themes.tsv",
            "chameleon.tsv",
            "extensions.tsv",
            "ru_engine_junk.txt",
    };

    private EngineData() {
    }

    public static synchronized String ensure(Context context) {
        File dir = new File(context.getFilesDir(), "engine-data");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("cannot create " + dir);
        }
        long stamp = 0L;
        try {
            stamp = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
        } catch (Exception ignored) {
        }
        String version = context.getPackageName() + ":" + stamp;
        File marker = new File(dir, ".version");
        boolean current = false;
        if (marker.isFile()) {
            try {
                byte[] mb = java.nio.file.Files.readAllBytes(marker.toPath());
                current = version.equals(new String(mb, java.nio.charset.StandardCharsets.UTF_8));
            } catch (IOException ignored) {
            }
        }
        boolean allPresent = current;
        if (allPresent) {
            for (String name : FILES) {
                File f = new File(dir, name);
                if (!f.isFile() || f.length() <= 0) {
                    allPresent = false;
                    break;
                }
            }
        }
        if (allPresent) return dir.getAbsolutePath();

        for (String name : FILES) {
            File out = new File(dir, name);
            File tmp = new File(dir, name + ".tmp");
            try (InputStream in = context.getAssets().open("data/" + name);
                 OutputStream os = new FileOutputStream(tmp)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    os.write(buf, 0, n);
                }
            } catch (IOException e) {
                throw new IllegalStateException("cannot extract engine data: " + name, e);
            }
            if (!tmp.renameTo(out)) {
                try (InputStream in = context.getAssets().open("data/" + name);
                     OutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        os.write(buf, 0, n);
                    }
                } catch (IOException e) {
                    throw new IllegalStateException("cannot extract engine data: " + name, e);
                }
                if (!tmp.delete()) tmp.deleteOnExit();
            }
        }
        try (FileOutputStream os = new FileOutputStream(marker)) {
            os.write(version.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
        return dir.getAbsolutePath();
    }
}
