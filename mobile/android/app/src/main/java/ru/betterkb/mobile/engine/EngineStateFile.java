package ru.betterkb.mobile.engine;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import ru.betterkb.mobile.logging.DebugLog;

/** Reads and atomically replaces the persisted engine state file. */
final class EngineStateFile {
    private static final int MAX_BYTES = 4 * 1024 * 1024;

    private final File file;

    EngineStateFile(File file) {
        this.file = file;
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
