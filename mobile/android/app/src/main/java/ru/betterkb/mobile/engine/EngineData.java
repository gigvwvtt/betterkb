package ru.betterkb.mobile.engine;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;

/**
 * Stages the bundled public engine data from APK assets to app storage.
 *
 * <p>The generated asset manifest splits the public pack into coherent groups.
 * Startup stages shared tables, morphology and the active language dictionary;
 * Q6 models are staged only when the active context model is enabled, and the
 * emoji keyword index is staged on the first search. An installed manifest
 * records per-file size/SHA-256 so updates copy only changed or missing files.
 */
public final class EngineData {
    static final String MARKER = ".version";
    static final String STATE_MARKER = ".staged";
    static final String PUBLIC_DIR = "engine-data";
    private static final String STATE_HEADER = "betterkb-engine-state\t1";

    static final String GROUP_CORE = "core";
    static final String GROUP_MORPHOLOGY = "morphology";
    static final String GROUP_DICT_RU = "dict_ru";
    static final String GROUP_DICT_EN = "dict_en";
    static final String GROUP_Q6_RU = "q6_ru";
    static final String GROUP_Q6_EN = "q6_en";
    static final String GROUP_EMOJI = "emoji";

    static final String TRIGGER_FULL = "full";
    static final String TRIGGER_STARTUP = "startup";
    static final String TRIGGER_LANGUAGE = "language";
    static final String TRIGGER_CONTEXT_MODEL = "context_model";
    static final String TRIGGER_STARTUP_Q6 = "startup_q6";
    static final String TRIGGER_EMOJI = "emoji";
    private static final String PROFILE_PUBLIC = "public";

    static final String[] STALE_FILES = {
            "ru_swipe_frequency.txt",
            "en_50k.txt",
            "ru_next_words.bin",
            "en_nwpv3.idx",
    };
    static final String[] FILES = {
            "ru_frequency.txt",
            "en_frequency.txt",
            "ru_frequency.bkdict",
            "en_frequency.bkdict",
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

    interface Source {
        InputStream open(String name) throws IOException;
    }

    static final class InstalledFile {
        final long bytes;
        final String sha256;

        InstalledFile(long bytes, String sha256) {
            this.bytes = bytes;
            this.sha256 = sha256;
        }
    }

    static final class StageResult {
        final String trigger;
        final String profile;
        final String groups;
        final int requested;
        final int copied;
        final int skipped;
        final long copiedBytes;
        final long skippedBytes;
        final int staleRemoved;
        final long manifestMs;
        final long stateMs;
        final long copyMs;
        final long markerMs;
        final long elapsedMs;
        final String result;
        final boolean stateRecovered;
        final boolean markerWriteFailed;

        StageResult(String trigger, String profile, String groups, int requested,
                    int copied, int skipped, long copiedBytes, long skippedBytes,
                    int staleRemoved, long manifestMs, long stateMs, long copyMs,
                    long markerMs, long elapsedMs, String result,
                    boolean stateRecovered, boolean markerWriteFailed) {
            this.trigger = trigger;
            this.profile = profile;
            this.groups = groups;
            this.requested = requested;
            this.copied = copied;
            this.skipped = skipped;
            this.copiedBytes = copiedBytes;
            this.skippedBytes = skippedBytes;
            this.staleRemoved = staleRemoved;
            this.manifestMs = manifestMs;
            this.stateMs = stateMs;
            this.copyMs = copyMs;
            this.markerMs = markerMs;
            this.elapsedMs = elapsedMs;
            this.result = result;
            this.stateRecovered = stateRecovered;
            this.markerWriteFailed = markerWriteFailed;
        }
    }

    private static final class InstalledState {
        final String version;
        final Map<String, InstalledFile> files;
        final boolean exists;
        final boolean valid;

        InstalledState(String version, Map<String, InstalledFile> files,
                       boolean exists, boolean valid) {
            this.version = version == null ? "" : version;
            this.files = files;
            this.exists = exists;
            this.valid = valid;
        }
    }

    private static final class AssetSource implements Source {
        private final AssetManager assets;

        AssetSource(AssetManager assets) {
            this.assets = assets;
        }

        @Override
        public InputStream open(String name) throws IOException {
            return assets.open("data/" + name);
        }
    }

    private EngineData() {
    }

    /**
     * Legacy full-pack entry point: stages every file in the public manifest.
     * Kept for instrumentation tests and direct callers that open a native
     * engine against a complete data directory.
     */
    public static synchronized String ensure(Context context) {
        Context app = appContext(context);
        long started = System.nanoTime();
        AssetSource source = new AssetSource(app.getAssets());
        EngineDataManifest manifest = readManifest(source, TRIGGER_FULL, PROFILE_PUBLIC, started);
        long manifestMs = (System.nanoTime() - started) / 1_000_000L;
        return ensureRequest(app, source, manifest, manifest.groups(), TRIGGER_FULL, started,
                manifestMs);
    }

    /**
     * Startup staging: shared tables, morphology and the primary language
     * dictionary (plus the persisted state language when it differs). Q6 stays
     * deferred to the background warmup task so the critical path never copies
     * or parses context models before the handle is open.
     */
    public static synchronized String ensureForStartup(Context context, String language,
                                                      boolean contextModel) {
        return ensureForStartup(context, language, null, contextModel);
    }

    static synchronized String ensureForStartup(Context context, String primaryLanguage,
                                               String stateLanguage, boolean contextModel) {
        Set<String> groups = startupBaseGroups(primaryLanguage);
        String stateLang = hintLanguage(stateLanguage);
        if (stateLang != null) groups.addAll(startupBaseGroups(stateLang));
        return ensureGroups(context, TRIGGER_STARTUP, groups);
    }

    /** Stages data needed before a language switch can load the target language. */
    public static synchronized String ensureForLanguage(Context context, String language,
                                                       boolean contextModel) {
        return ensureGroups(context, TRIGGER_LANGUAGE,
                startupGroups(language, contextModel));
    }

    /** Stages the Q6 model for an active language after context_model is enabled. */
    public static synchronized String ensureForContextModel(Context context, String language) {
        return ensureGroups(context, TRIGGER_CONTEXT_MODEL, startupGroups(language, true));
    }

    /** Stages only the active language Q6 model for the post-open warmup task. */
    public static synchronized String ensureForStartupQ6(Context context, String language) {
        Set<String> groups = new LinkedHashSet<>();
        groups.add(startupQ6Group(language));
        return ensureGroups(context, TRIGGER_STARTUP_Q6, groups);
    }

    /** Stages the emoji keyword index on first emoji search. */
    public static synchronized String ensureForEmoji(Context context) {
        Set<String> groups = new LinkedHashSet<>();
        groups.add(GROUP_EMOJI);
        return ensureGroups(context, TRIGGER_EMOJI, groups);
    }

    private static String ensureGroups(Context context, String trigger, Set<String> groups) {
        Context app = appContext(context);
        long started = System.nanoTime();
        AssetSource source = new AssetSource(app.getAssets());
        EngineDataManifest manifest = readManifest(source, trigger, PROFILE_PUBLIC, started);
        long manifestMs = (System.nanoTime() - started) / 1_000_000L;
        return ensureRequest(app, source, manifest, groups, trigger, started, manifestMs);
    }

    private static String ensureRequest(Context app, Source source, EngineDataManifest manifest,
                                        Set<String> groups, String trigger, long startedNs,
                                        long manifestMs) {
        File dir = publicDir(app);
        stageInternal(dir, source, manifest, groups, version(app),
                trigger, PROFILE_PUBLIC, startedNs, manifestMs);
        return dir.getAbsolutePath();
    }

    static File publicDir(Context context) {
        return new File(appContext(context).getFilesDir(), PUBLIC_DIR);
    }

    static boolean stagesPublicFiles(DataProfile.Resolution resolution) {
        return resolution != null && !resolution.isPrivate();
    }

    static Set<String> startupBaseGroups(String language) {
        String lang = runtimeLanguage(language);
        Set<String> groups = new LinkedHashSet<>();
        groups.add(GROUP_CORE);
        groups.add(GROUP_MORPHOLOGY);
        groups.add("en".equals(lang) ? GROUP_DICT_EN : GROUP_DICT_RU);
        return groups;
    }

    static String startupQ6Group(String language) {
        return "en".equals(runtimeLanguage(language)) ? GROUP_Q6_EN : GROUP_Q6_RU;
    }

    static Set<String> startupGroups(String language, boolean contextModel) {
        Set<String> groups = startupBaseGroups(language);
        if (contextModel) groups.add(startupQ6Group(language));
        return groups;
    }

    /** Normalizes a language code exactly like the Android FFI parser (unknown falls back to ru). */
    static String runtimeLanguage(String code) {
        return "en".equals(hintLanguage(code)) ? "en" : "ru";
    }

    /** Returns ru/en only for known language aliases, or null for unknown persisted values. */
    static String hintLanguage(String raw) {
        if (raw == null) return null;
        String value = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (value.startsWith("en")) return "en";
        if (value.startsWith("ru")) return "ru";
        return null;
    }

    private static Context appContext(Context context) {
        Context app = context.getApplicationContext();
        return app != null ? app : context;
    }

    private static String version(Context app) {
        long stamp = 0L;
        try {
            stamp = app.getPackageManager()
                    .getPackageInfo(app.getPackageName(), 0).lastUpdateTime;
        } catch (Exception ex) {
            if (DebugLog.isEnabled()) {
                DebugLog.d(DebugLog.PERF_TAG, "ev=data.package_stamp_failed");
            }
        }
        return app.getPackageName() + ":" + stamp;
    }

    private static EngineDataManifest readManifest(Source source, String trigger,
                                                    String profile, long startedNs) {
        try (InputStream in = source.open(EngineDataManifest.ASSET_PATH)) {
            return EngineDataManifest.parse(readText(in));
        } catch (IOException ex) {
            throw fail(trigger, profile, EngineDataManifest.ASSET_PATH,
                    "manifest_missing", ex, startedNs);
        } catch (RuntimeException ex) {
            throw fail(trigger, profile, EngineDataManifest.ASSET_PATH,
                    "manifest_invalid", ex, startedNs);
        }
    }

    static StageResult stageInternal(File dir, Source source, EngineDataManifest manifest,
                                     Set<String> groups, String version, String trigger,
                                     String profile, long startedNs) {
        return stageInternal(dir, source, manifest, groups, version, trigger, profile,
                startedNs, 0L);
    }

    static StageResult stageInternal(File dir, Source source, EngineDataManifest manifest,
                                     Set<String> groups, String version, String trigger,
                                     String profile, long startedNs, long manifestMs) {
        Set<String> requestedGroups = new TreeSet<>(groups == null ? Collections.<String>emptySet() : groups);
        if (requestedGroups.isEmpty()) {
            throw fail(trigger, profile, "", "group_missing", null, startedNs);
        }
        List<String> missingGroups = manifest.missingGroups(requestedGroups);
        if (!missingGroups.isEmpty()) {
            throw fail(trigger, profile, String.join(",", missingGroups),
                    "group_missing", null, startedNs);
        }
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw fail(trigger, profile, PUBLIC_DIR, "dir_create_failed", null, startedNs);
        }

        long stateStart = System.nanoTime();
        int staleRemoved = removeStaleData(dir);
        InstalledState state = readInstalledState(dir);
        long stateMs = Math.max(0L, (System.nanoTime() - stateStart) / 1_000_000L);
        boolean stateRecovered = state.exists && !state.valid;
        if (stateRecovered && DebugLog.isEnabled()) {
            DebugLog.w("betterkb.data", "ev=data.state_recovered reason=corrupt file=" + STATE_MARKER);
        }

        List<EngineDataManifest.Entry> selected = manifest.select(requestedGroups);
        Map<String, InstalledFile> installed = new LinkedHashMap<>();
        for (Map.Entry<String, InstalledFile> previous : state.files.entrySet()) {
            if (manifest.entry(previous.getKey()) != null) {
                installed.put(previous.getKey(), previous.getValue());
            }
        }

        int copied = 0;
        int skipped = 0;
        int adopted = 0;
        long copiedBytes = 0L;
        long skippedBytes = 0L;
        byte[] buffer = new byte[64 * 1024];
        long copyStart = System.nanoTime();
        for (EngineDataManifest.Entry entry : selected) {
            File out = new File(dir, entry.path);
            File tmp = new File(dir, entry.path + ".tmp");
            deleteQuiet(tmp);
            InstalledFile previous = installed.get(entry.path);
            boolean current = out.isFile() && out.length() == entry.bytes && entry.bytes > 0L;
            if (current && previous != null
                    && previous.bytes == entry.bytes && previous.sha256.equals(entry.sha256)) {
                skipped++;
                skippedBytes += entry.bytes;
                continue;
            }
            if (current) {
                String existingSha = sha256File(out);
                if (entry.sha256.equals(existingSha)) {
                    installed.put(entry.path, new InstalledFile(entry.bytes, entry.sha256));
                    skipped++;
                    skippedBytes += entry.bytes;
                    adopted++;
                    continue;
                }
            }
            copyVerified(dir, source, entry, out, tmp, buffer, trigger, profile, startedNs);
            installed.put(entry.path, new InstalledFile(entry.bytes, entry.sha256));
            copied++;
            copiedBytes += entry.bytes;
        }
        long copyMs = Math.max(0L, (System.nanoTime() - copyStart) / 1_000_000L);

        long markerStart = System.nanoTime();
        boolean stateDirty = !state.exists || !state.valid || !version.equals(state.version)
                || copied > 0 || adopted > 0;
        boolean markerWriteFailed = false;
        if (stateDirty) {
            if (!writeTextAtomic(new File(dir, STATE_MARKER),
                    formatInstalledState(version, installed, manifest))) {
                markerWriteFailed = true;
            }
        }
        if (!version.equals(readTextOrNull(new File(dir, MARKER)))) {
            if (!writeTextAtomic(new File(dir, MARKER), version)) {
                markerWriteFailed = true;
            }
        }
        long markerMs = Math.max(0L, (System.nanoTime() - markerStart) / 1_000_000L);
        if (markerWriteFailed && DebugLog.isEnabled()) {
            DebugLog.w("betterkb.data", "ev=data.marker_write_failed trigger=" + trigger
                    + " file=" + STATE_MARKER);
        }

        long elapsedMs = Math.max(0L, (System.nanoTime() - startedNs) / 1_000_000L);
        String result = copied > 0 ? "copied" : "up_to_date";
        String groupList = String.join(",", requestedGroups);
        StageResult stageResult = new StageResult(trigger, profile, groupList, selected.size(),
                copied, skipped, copiedBytes, skippedBytes, staleRemoved, manifestMs, stateMs,
                copyMs, markerMs, elapsedMs, result, stateRecovered || adopted > 0,
                markerWriteFailed);
        logStageResult(stageResult);
        return stageResult;
    }

    private static void copyVerified(File dir, Source source, EngineDataManifest.Entry entry,
                                     File out, File tmp, byte[] buffer, String trigger,
                                     String profile, long startedNs) {
        File parent = out.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            deleteQuiet(tmp);
            throw fail(trigger, profile, entry.path, "dir_create_failed", null, startedNs);
        }
        InputStream opened;
        try {
            opened = source.open(entry.path);
        } catch (IOException ex) {
            deleteQuiet(tmp);
            throw fail(trigger, profile, entry.path, "source_missing", ex, startedNs);
        }
        MessageDigest digest = sha256();
        long total = 0L;
        try (InputStream in = opened; OutputStream os = new FileOutputStream(tmp)) {
            int n;
            while ((n = in.read(buffer)) > 0) {
                digest.update(buffer, 0, n);
                os.write(buffer, 0, n);
                total += n;
            }
        } catch (IOException ex) {
            deleteQuiet(tmp);
            throw fail(trigger, profile, entry.path, "copy_failed", ex, startedNs);
        }
        if (total != entry.bytes) {
            deleteQuiet(tmp);
            throw fail(trigger, profile, entry.path, "size_mismatch", null, startedNs);
        }
        if (!entry.sha256.equals(hex(digest.digest()))) {
            deleteQuiet(tmp);
            throw fail(trigger, profile, entry.path, "hash_mismatch", null, startedNs);
        }
        try {
            moveReplace(tmp, out);
        } catch (IOException ex) {
            deleteQuiet(tmp);
            throw fail(trigger, profile, entry.path, "rename_failed", ex, startedNs);
        }
    }

    private static void moveReplace(File src, File dst) throws IOException {
        try {
            Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static int removeStaleData(File dir) {
        int removed = 0;
        for (String name : STALE_FILES) {
            File f = new File(dir, name);
            if (f.isFile()) {
                if (f.delete()) {
                    removed++;
                } else {
                    f.deleteOnExit();
                }
            }
        }
        return removed;
    }

    private static InstalledState readInstalledState(File dir) {
        File file = new File(dir, STATE_MARKER);
        if (!file.isFile()) {
            return new InstalledState("", new LinkedHashMap<String, InstalledFile>(), false, false);
        }
        try {
            String text = readText(new FileInputStream(file));
            String version = "";
            Map<String, InstalledFile> files = new LinkedHashMap<>();
            boolean headerSeen = false;
            String[] lines = text.split("\n", -1);
            for (String raw : lines) {
                String line = raw.endsWith("\r") ? raw.substring(0, raw.length() - 1) : raw;
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (!headerSeen) {
                    if (!STATE_HEADER.equals(line)) throw new IllegalArgumentException("bad state header");
                    headerSeen = true;
                    continue;
                }
                String[] cols = line.split("\t", -1);
                if (cols.length == 2 && "version".equals(cols[0])) {
                    version = cols[1];
                } else if (cols.length == 4 && "file".equals(cols[0])) {
                    long bytes = Long.parseLong(cols[2]);
                    String sha = cols[3].toLowerCase(java.util.Locale.ROOT);
                    if (bytes <= 0L || !validSha(sha)) throw new IllegalArgumentException("bad state entry");
                    files.put(cols[1], new InstalledFile(bytes, sha));
                } else {
                    throw new IllegalArgumentException("bad state line");
                }
            }
            if (!headerSeen) throw new IllegalArgumentException("missing state header");
            return new InstalledState(version, files, true, true);
        } catch (IOException | RuntimeException ex) {
            return new InstalledState("", new LinkedHashMap<String, InstalledFile>(), true, false);
        }
    }

    private static String formatInstalledState(String version, Map<String, InstalledFile> installed,
                                               EngineDataManifest manifest) {
        StringBuilder out = new StringBuilder();
        out.append(STATE_HEADER).append('\n');
        out.append("version\t").append(version).append('\n');
        for (EngineDataManifest.Entry entry : manifest.entries()) {
            InstalledFile file = installed.get(entry.path);
            if (file == null) continue;
            out.append("file\t").append(entry.path).append('\t')
                    .append(file.bytes).append('\t').append(file.sha256).append('\n');
        }
        return out.toString();
    }

    private static boolean validSha(String sha) {
        if (sha == null || sha.length() != 64) return false;
        for (int i = 0; i < sha.length(); i++) {
            char c = sha.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
            if (!hex) return false;
        }
        return true;
    }

    private static boolean writeTextAtomic(File file, String text) {
        File parent = file.getParentFile();
        if (parent == null) return false;
        if (!parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            return false;
        }
        File tmp = new File(parent, file.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            out.write(bytes);
            out.getFD().sync();
        } catch (IOException ex) {
            deleteQuiet(tmp);
            return false;
        }
        try {
            moveReplace(tmp, file);
            return true;
        } catch (IOException ex) {
            deleteQuiet(tmp);
            return false;
        }
    }

    private static String readText(InputStream in) throws IOException {
        try (InputStream input = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = input.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String readTextOrNull(File file) {
        if (!file.isFile()) return null;
        try {
            return readText(new FileInputStream(file));
        } catch (IOException ex) {
            return null;
        }
    }

    private static String sha256File(File file) {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest digest = sha256();
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) digest.update(buf, 0, n);
            return hex(digest.digest());
        } catch (IOException ex) {
            return null;
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String hex(byte[] bytes) {
        char[] out = new char[bytes.length * 2];
        final char[] digits = "0123456789abcdef".toCharArray();
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            out[i * 2] = digits[v >>> 4];
            out[i * 2 + 1] = digits[v & 0x0F];
        }
        return new String(out);
    }

    private static void deleteQuiet(File file) {
        if (file != null && file.isFile() && !file.delete()) {
            file.deleteOnExit();
        }
    }

    static String formatStageEvent(StageResult result) {
        return "ev=data.stage"
                + " trigger=" + result.trigger
                + " profile=" + result.profile
                + " groups=" + result.groups
                + " requested=" + result.requested
                + " copied=" + result.copied
                + " skipped=" + result.skipped
                + " copied_bytes=" + result.copiedBytes
                + " skipped_bytes=" + result.skippedBytes
                + " stale_removed=" + result.staleRemoved
                + " state=" + (result.stateRecovered ? "recovered" : "ok")
                + " marker=" + (result.markerWriteFailed ? "write_failed" : "ok")
                + " manifest_ms=" + result.manifestMs
                + " state_ms=" + result.stateMs
                + " copy_ms=" + result.copyMs
                + " marker_ms=" + result.markerMs
                + " elapsed_ms=" + result.elapsedMs
                + " result=" + result.result;
    }

    static String formatStageSession(StageResult result) {
        return "data.stage"
                + " trigger=" + result.trigger
                + " profile=" + result.profile
                + " groups=" + result.groups
                + " copied=" + result.copied
                + " skipped=" + result.skipped
                + " copied_bytes=" + result.copiedBytes
                + " skipped_bytes=" + result.skippedBytes
                + " elapsed_ms=" + result.elapsedMs
                + " result=" + result.result;
    }

    private static void logStageResult(StageResult result) {
        if (DebugMetrics.isEnabled()) {
            DebugMetrics.observe("data.stage_ms", result.elapsedMs);
            DebugMetrics.observe("data.stage.manifest_ms", result.manifestMs);
            DebugMetrics.observe("data.stage.state_ms", result.stateMs);
            DebugMetrics.observe("data.stage.copy_ms", result.copyMs);
            DebugMetrics.observe("data.stage.marker_ms", result.markerMs);
            DebugMetrics.observe("data.stage.requested", result.requested);
            DebugMetrics.observe("data.stage.copied", result.copied);
            DebugMetrics.observe("data.stage.skipped", result.skipped);
            DebugMetrics.observe("data.stage.bytes_copied", result.copiedBytes);
            DebugMetrics.observe("data.stage.bytes_skipped", result.skippedBytes);
            if (result.copied > 0) DebugMetrics.increment("data.stage.result.copied");
            else DebugMetrics.increment("data.stage.result.up_to_date");
            if (result.stateRecovered) DebugMetrics.increment("data.stage.state_recovered");
            if (result.markerWriteFailed) DebugMetrics.increment("data.stage.marker_write_failed");
        }
        if (DebugLog.isEnabled()) {
            DebugLog.i("betterkb.data", formatStageEvent(result));
            DebugLog.session(formatStageSession(result));
        }
    }

    static String formatFailureEvent(String trigger, String profile, String file,
                                     String reason, long elapsedMs) {
        String safeTrigger = trigger == null ? "" : trigger;
        String safeProfile = profile == null ? "" : profile;
        String safeFile = file == null ? "" : file;
        return "ev=data.stage_failed"
                + " trigger=" + safeTrigger
                + " profile=" + safeProfile
                + (safeFile.isEmpty() ? "" : " file=" + safeFile)
                + " reason=" + reason
                + " elapsed_ms=" + elapsedMs;
    }

    private static IllegalStateException fail(String trigger, String profile, String file,
                                              String reason, Throwable cause, long startedNs) {
        long elapsedMs = Math.max(0L, (System.nanoTime() - startedNs) / 1_000_000L);
        String safeTrigger = trigger == null ? "" : trigger;
        String safeProfile = profile == null ? "" : profile;
        String safeFile = file == null ? "" : file;
        if (DebugMetrics.isEnabled()) {
            DebugMetrics.increment("data.stage.failure");
            DebugMetrics.increment("data.stage.fail." + reason);
        }
        if (DebugLog.isEnabled()) {
            DebugLog.w("betterkb.data", formatFailureEvent(trigger, profile, file, reason, elapsedMs),
                    cause);
            DebugLog.session("data.stage.failed trigger=" + safeTrigger
                    + " profile=" + safeProfile
                    + " reason=" + reason);
        }
        return new IllegalStateException("engine data staging failed (" + reason + ")"
                + (safeFile.isEmpty() ? "" : ": " + safeFile), cause);
    }

    /** True when the legacy marker matches this version and all public files are non-empty. */
    static boolean dataCurrent(File dir, String version) {
        File marker = new File(dir, MARKER);
        boolean current = false;
        if (marker.isFile()) {
            try {
                byte[] mb = Files.readAllBytes(marker.toPath());
                current = version.equals(new String(mb, StandardCharsets.UTF_8));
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
