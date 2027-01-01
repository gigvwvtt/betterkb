package ru.betterkb.mobile.engine;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import ru.betterkb.mobile.logging.DebugLog;

/** Reads and atomically replaces the persisted engine state file. */
final class EngineStateFile {
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final int HINT_MAX_LINES = 512;

    static final class DataHints {
        final String language;
        final Boolean contextModel;

        DataHints(String language, Boolean contextModel) {
            this.language = language;
            this.contextModel = contextModel;
        }
    }

    private final File file;

    EngineStateFile(File file) {
        this.file = file;
    }

    /**
     * Reads the persisted active language and context_model flag from the top
     * of state.txt before native open decides which data files to request.
     */
    DataHints readDataHints() {
        if (!file.isFile()) return new DataHints(null, null);
        String language = null;
        Boolean contextModel = null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            int lines = 0;
            String line;
            while ((line = reader.readLine()) != null && lines < HINT_MAX_LINES) {
                lines++;
                if (line.startsWith("ru_user_begin") || line.startsWith("#")) {
                    if (line.startsWith("ru_user_begin")) break;
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length >= 3 && "setting".equals(parts[0])
                        && ("context_model".equals(parts[1]) || "contextModel".equals(parts[1]))) {
                    if ("0".equals(parts[2])) contextModel = Boolean.FALSE;
                    else if ("1".equals(parts[2])) contextModel = Boolean.TRUE;
                } else if (parts.length >= 3 && "string".equals(parts[0])
                        && "language".equals(parts[1])) {
                    String parsed = EngineData.hintLanguage(parts[2]);
                    if (parsed != null) language = parsed;
                }
                if (language != null && contextModel != null) break;
            }
        } catch (IOException ex) {
            if (DebugLog.isEnabled()) {
                DebugLog.w("betterkb.storage", "ev=storage.state_hints_read_fail", ex);
            }
        }
        return new DataHints(language, contextModel);
    }

    boolean exists() {
        return file.isFile();
    }

    /** Returns the UTF-8 file contents, or null when missing or unreadable. */
    String read() {
        if (!file.isFile()) return null;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[(int) Math.min(file.length(), MAX_BYTES)];
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) break;
                off += n;
            }
            return new String(buf, 0, off, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            if (DebugLog.isEnabled()) {
                DebugLog.w("betterkb.storage", "ev=storage.state_read_fail", ex);
            }
            return null;
        }
    }

    /** Writes through a synced temporary file and renames it over the state file. */
    boolean write(String state) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            File tmp = new File(parent, file.getName() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(state.getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            if (!tmp.renameTo(file)) {
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(state.getBytes(StandardCharsets.UTF_8));
                }
                if (!tmp.delete()) tmp.deleteOnExit();
            }
            return true;
        } catch (IOException ex) {
            return false;
        }
    }
}
