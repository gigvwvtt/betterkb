package ru.betterkb.mobile.engine;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * App-private storage for user-provided frequency packs. Files live beside the
 * staged public data as {@code <lang>_frequency.user.txt}, which the engine
 * checks before the public dictionary. The public staging manifest never owns
 * or overwrites these files.
 */
public final class PrivateFrequencyPackStore {
    public static final String META_HEADER = "betterkb-private-pack\t1";

    private PrivateFrequencyPackStore() {
    }

    public static File dataDir(File filesDir) {
        return new File(filesDir, EngineData.PUBLIC_DIR);
    }

    public static File packFile(File dataDir, String language) {
        return new File(dataDir, PrivateFrequencyPack.fileName(language));
    }

    public static File metaFile(File dataDir, String language) {
        return new File(dataDir, PrivateFrequencyPack.metaName(language));
    }

    public static File companionFile(File dataDir, String language) {
        return new File(dataDir, PrivateFrequencyPack.companionName(language));
    }

    public static final class Info {
        public final boolean installed;
        public final long bytes;
        public final int words;
        public final String sha256;

        Info(boolean installed, long bytes, int words, String sha256) {
            this.installed = installed;
            this.bytes = bytes;
            this.words = words;
            this.sha256 = sha256 == null ? "" : sha256;
        }

        public static Info notInstalled() {
            return new Info(false, 0L, 0, "");
        }
    }

    public static Info read(File dataDir, String language) {
        File pack = packFile(dataDir, language);
        if (!pack.isFile() || pack.length() <= 0L) return Info.notInstalled();
        long bytes = pack.length();
        int words = 0;
        String sha = "";
        File meta = metaFile(dataDir, language);
        if (meta.isFile()) {
            try {
                String text = new String(Files.readAllBytes(meta.toPath()), StandardCharsets.UTF_8);
                String[] lines = text.split("\n");
                long metaBytes = -1L;
                for (String raw : lines) {
                    String line = raw.endsWith("\r") ? raw.substring(0, raw.length() - 1) : raw;
                    if (line.startsWith("bytes=")) {
                        try {
                            metaBytes = Long.parseLong(line.substring("bytes=".length()));
                        } catch (NumberFormatException ignored) {
                            metaBytes = -1L;
                        }
                    } else if (line.startsWith("words=")) {
                        try {
                            words = Integer.parseInt(line.substring("words=".length()));
                        } catch (NumberFormatException ignored) {
                            words = 0;
                        }
                    } else if (line.startsWith("sha256=")) {
                        sha = line.substring("sha256=".length()).trim();
                    }
                }
                if (metaBytes != bytes) words = 0;
            } catch (IOException | RuntimeException ignored) {
                words = 0;
                sha = "";
            }
        }
        if (words < 0) words = 0;
        return new Info(true, bytes, words, sha);
    }

    public static final class Previous {
        final File dataDir;
        final String language;
        final byte[] text;
        final byte[] meta;
        final byte[] companion;
        final boolean hadText;

        Previous(File dataDir, String language, byte[] text, byte[] meta, byte[] companion,
                 boolean hadText) {
            this.dataDir = dataDir;
            this.language = language;
            this.text = text;
            this.meta = meta;
            this.companion = companion;
            this.hadText = hadText;
        }

        public boolean hadInstalledPack() {
            return hadText;
        }

        public void restore() throws IOException {
            restoreFile(packFile(dataDir, language), text);
            restoreFile(metaFile(dataDir, language), meta);
            restoreFile(companionFile(dataDir, language), companion);
        }

        private static void restoreFile(File target, byte[] old) throws IOException {
            if (old != null) {
                writeAtomic(target, old);
            } else {
                deleteIfExists(target);
            }
        }
    }

    public static Previous install(File dataDir, String language, byte[] data,
                                   PrivateFrequencyPack.Result validation, String sha256)
            throws IOException {
        if (data == null || validation == null || !validation.ok()) {
            throw new IllegalArgumentException("invalid private frequency pack");
        }
        if (!dataDir.isDirectory() && !dataDir.mkdirs() && !dataDir.isDirectory()) {
            throw new IOException("data dir unavailable");
        }
        File pack = packFile(dataDir, language);
        File meta = metaFile(dataDir, language);
        File companion = companionFile(dataDir, language);
        Previous previous = capture(dataDir, language);
        byte[] metaBytes = (META_HEADER + "\n"
                + "lang=" + PrivateFrequencyPack.normalizeLanguage(language) + "\n"
                + "words=" + validation.words + "\n"
                + "bytes=" + data.length + "\n"
                + "sha256=" + (sha256 == null ? "" : sha256) + "\n")
                .getBytes(StandardCharsets.UTF_8);
        try {
            writeAtomic(pack, data);
            writeAtomic(meta, metaBytes);
            deleteIfExists(companion);
            return previous;
        } catch (IOException | RuntimeException ex) {
            restoreAfterFailure(previous, ex);
            throw ex;
        }
    }

    public static Previous remove(File dataDir, String language) throws IOException {
        Previous previous = capture(dataDir, language);
        if (!previous.hadText) return previous;
        try {
            deleteIfExists(packFile(dataDir, language));
            deleteIfExists(metaFile(dataDir, language));
            deleteIfExists(companionFile(dataDir, language));
            return previous;
        } catch (IOException | RuntimeException ex) {
            restoreAfterFailure(previous, ex);
            throw ex;
        }
    }

    private static void restoreAfterFailure(Previous previous, Throwable original) {
        try {
            previous.restore();
        } catch (IOException | RuntimeException restoreError) {
            original.addSuppressed(restoreError);
        }
    }

    private static Previous capture(File dataDir, String language) throws IOException {
        File pack = packFile(dataDir, language);
        byte[] text = readIfExists(pack);
        byte[] meta = readIfExists(metaFile(dataDir, language));
        byte[] companion = readIfExists(companionFile(dataDir, language));
        return new Previous(dataDir, language, text, meta, companion, text != null);
    }

    private static byte[] readIfExists(File file) throws IOException {
        if (file == null || !file.isFile()) return null;
        return Files.readAllBytes(file.toPath());
    }

    static void writeAtomic(File target, byte[] data) throws IOException {
        File dir = target.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("dir unavailable");
        }
        File tmp = new File(dir, target.getName() + ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(data);
                try {
                    out.getFD().sync();
                } catch (IOException ignored) {
                }
            }
            try {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp.toPath(), target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            deleteQuiet(tmp);
        }
    }

    private static void deleteIfExists(File file) throws IOException {
        if (file == null) return;
        if (file.exists() && !Files.deleteIfExists(file.toPath())) {
            throw new IOException("delete failed");
        }
    }

    private static void deleteQuiet(File file) {
        if (file == null) return;
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException ignored) {
        }
    }
}
