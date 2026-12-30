package ru.betterkb.mobile;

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
        for (String name : FILES) {
            File out = new File(dir, name);
            if (out.exists() && out.length() > 0) continue;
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
        }
        return dir.getAbsolutePath();
    }
}
