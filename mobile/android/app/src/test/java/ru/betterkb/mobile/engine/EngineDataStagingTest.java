package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ru.betterkb.mobile.logging.DebugMetrics;

public class EngineDataStagingTest {
    private final List<Path> tempDirs = new ArrayList<>();

    @After
    public void cleanup() throws IOException {
        DebugMetrics.resetForTests();
        for (Path dir : tempDirs) {
            if (dir == null || !Files.exists(dir)) continue;
            try (java.util.stream.Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {
                    }
                });
            }
        }
        tempDirs.clear();
    }

    private File tempDir() throws IOException {
        Path dir = Files.createTempDirectory("bkb-stage-");
        tempDirs.add(dir);
        return dir.toFile();
    }

    private static String groupFor(String path) {
        if ("emoji_keywords.tsv".equals(path)) return EngineData.GROUP_EMOJI;
        if ("q6_ru.bin".equals(path)) return EngineData.GROUP_Q6_RU;
        if ("q6_en.bin".equals(path)) return EngineData.GROUP_Q6_EN;
        if ("ru_frequency.txt".equals(path) || "ru_frequency.bkdict".equals(path))
            return EngineData.GROUP_DICT_RU;
        if ("en_frequency.txt".equals(path) || "en_frequency.bkdict".equals(path))
            return EngineData.GROUP_DICT_EN;
        if (path.startsWith("open_morphology/")) return EngineData.GROUP_MORPHOLOGY;
        return EngineData.GROUP_CORE;
    }

    private static Map<String, byte[]> freshFiles() {
        Map<String, byte[]> files = new LinkedHashMap<>();
        for (String path : EngineData.FILES) {
            files.put(path, ("fixture-content:" + path).getBytes(StandardCharsets.UTF_8));
        }
        return files;
    }

    private static Set<String> allGroups() {
        return new LinkedHashSet<>(Arrays.asList(
                EngineData.GROUP_CORE,
                EngineData.GROUP_MORPHOLOGY,
                EngineData.GROUP_DICT_RU,
                EngineData.GROUP_DICT_EN,
                EngineData.GROUP_Q6_RU,
                EngineData.GROUP_Q6_EN,
                EngineData.GROUP_EMOJI));
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] out = digest.digest(bytes);
            StringBuilder hex = new StringBuilder(out.length * 2);
            for (byte b : out) hex.append(String.format("%02x", b & 0xff));
            return hex.toString();
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }

    private static String manifestText(Map<String, byte[]> files) {
        StringBuilder out = new StringBuilder("betterkb-engine-manifest\t1\n");
        for (String path : EngineData.FILES) {
            byte[] content = files.get(path);
            if (content == null) continue;
            out.append(groupFor(path)).append('\t')
                    .append(path).append('\t')
                    .append(content.length).append('\t')
                    .append(sha256Hex(content)).append('\n');
        }
        return out.toString();
    }

    private static EngineData.Source sourceOf(Map<String, byte[]> files) {
        return name -> {
            byte[] content = files.get(name);
            if (content == null) throw new FileNotFoundException(name);
            return new ByteArrayInputStream(content);
        };
    }

    private static EngineData.StageResult stage(File dir, Map<String, byte[]> files,
                                                Set<String> groups, String version) {
        return stageWithManifest(dir, files, manifestText(files), groups, version);
    }

    private static EngineData.StageResult stageWithManifest(File dir, Map<String, byte[]> files,
                                                            String manifestText, Set<String> groups,
                                                            String version) {
        EngineDataManifest manifest = EngineDataManifest.parse(manifestText);
        return EngineData.stageInternal(dir, sourceOf(files), manifest, groups, version,
                "test", "public", System.nanoTime());
    }

    private static byte[] readBytes(File file) throws IOException {
        return Files.readAllBytes(file.toPath());
    }

    private static long bytesFor(Map<String, byte[]> files, String... groups) {
        Set<String> wanted = new LinkedHashSet<>(Arrays.asList(groups));
        long total = 0L;
        for (Map.Entry<String, byte[]> entry : files.entrySet()) {
            if (wanted.contains(groupFor(entry.getKey()))) total += entry.getValue().length;
        }
        return total;
    }

    private static void assertBadManifest(String text) {
        try {
            EngineDataManifest.parse(text);
            throw new AssertionError("manifest should be rejected: " + text);
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void manifestParsesGroupsAndSelectsOnlyRequestedFiles() {
        Map<String, byte[]> files = freshFiles();
        EngineDataManifest manifest = EngineDataManifest.parse(manifestText(files));
        assertEquals(EngineData.FILES.length, manifest.entries().size());
        assertEquals(7, manifest.groups().size());
        assertTrue(manifest.missingGroups(new LinkedHashSet<>(
                Arrays.asList(EngineData.GROUP_CORE, "nope"))).contains("nope"));

        Set<String> ruOff = EngineData.startupGroups("ru", false);
        assertEquals(new LinkedHashSet<>(Arrays.asList(
                EngineData.GROUP_CORE, EngineData.GROUP_MORPHOLOGY,
                EngineData.GROUP_DICT_RU)), ruOff);
        List<EngineDataManifest.Entry> selected = manifest.select(ruOff);
        assertEquals(15, selected.size());
        for (EngineDataManifest.Entry entry : selected) {
            assertTrue(ruOff.contains(entry.group));
            assertFalse(entry.path.equals("q6_ru.bin"));
            assertFalse(entry.path.equals("q6_en.bin"));
            assertFalse(entry.path.equals("emoji_keywords.tsv"));
        }
        Set<String> enOn = EngineData.startupGroups("en", true);
        assertTrue(enOn.contains(EngineData.GROUP_DICT_EN));
        assertTrue(enOn.contains(EngineData.GROUP_Q6_EN));
        assertFalse(enOn.contains(EngineData.GROUP_DICT_RU));
        assertFalse(enOn.contains(EngineData.GROUP_Q6_RU));

        assertEquals("en", EngineData.runtimeLanguage("en-US"));
        assertEquals("ru", EngineData.runtimeLanguage("unknown"));
        assertEquals("en", EngineData.hintLanguage("English (US)"));
        assertNull(EngineData.hintLanguage("de"));

        assertBadManifest("bad-header\n");
        assertBadManifest("betterkb-engine-manifest\t1\ncore\t../escape\t3\t"
                + sha256Hex(new byte[]{1, 2, 3}) + "\n");
        assertBadManifest("betterkb-engine-manifest\t1\ncore\ta\t0\t"
                + sha256Hex(new byte[0]) + "\n");
    }

    @Test
    public void startupBaseGroupsDeferQ6ToBackgroundWarmup() {
        assertEquals(new LinkedHashSet<>(Arrays.asList(
                EngineData.GROUP_CORE, EngineData.GROUP_MORPHOLOGY,
                EngineData.GROUP_DICT_RU)), EngineData.startupBaseGroups("ru"));
        assertEquals(new LinkedHashSet<>(Arrays.asList(
                EngineData.GROUP_CORE, EngineData.GROUP_MORPHOLOGY,
                EngineData.GROUP_DICT_EN)), EngineData.startupBaseGroups("en-US"));
        assertEquals(EngineData.GROUP_Q6_RU, EngineData.startupQ6Group("ru"));
        assertEquals(EngineData.GROUP_Q6_EN, EngineData.startupQ6Group("en"));
        assertEquals(EngineData.GROUP_Q6_RU, EngineData.startupQ6Group("unknown"));
        assertFalse(EngineData.startupBaseGroups("ru").contains(EngineData.GROUP_Q6_RU));
        assertTrue(EngineData.startupGroups("ru", true).contains(EngineData.GROUP_Q6_RU));
    }

    @Test
    public void startupCopiesCoreMorphologyActiveDictionaryAndSkipsDisabledQ6() throws IOException {
        File dir = tempDir();
        Map<String, byte[]> files = freshFiles();
        String version = "ru.betterkb.mobile:1";

        EngineData.StageResult first = stage(dir, files,
                EngineData.startupGroups("ru", false), version);
        assertEquals(15, first.requested);
        assertEquals(15, first.copied);
        assertEquals(0, first.skipped);
        assertEquals(0L, first.skippedBytes);
        assertEquals(bytesFor(files, EngineData.GROUP_CORE, EngineData.GROUP_MORPHOLOGY,
                EngineData.GROUP_DICT_RU), first.copiedBytes);
        assertEquals("copied", first.result);
        assertFalse(first.stateRecovered);
        assertFalse(first.markerWriteFailed);

        assertTrue(new File(dir, "ru_frequency.txt").isFile());
        assertTrue(new File(dir, "ru_frequency.bkdict").isFile());
        assertTrue(new File(dir, "open_morphology/ru_lexicon.bin").isFile());
        assertFalse(new File(dir, "en_frequency.txt").exists());
        assertFalse(new File(dir, "q6_ru.bin").exists());
        assertFalse(new File(dir, "q6_en.bin").exists());
        assertFalse(new File(dir, "emoji_keywords.tsv").exists());
        assertFalse(new File(dir, "ru_frequency.txt.tmp").exists());
        assertEquals(version, new String(readBytes(new File(dir, EngineData.MARKER)),
                StandardCharsets.UTF_8));

        EngineData.StageResult second = stage(dir, files,
                EngineData.startupGroups("ru", false), version);
        assertEquals(0, second.copied);
        assertEquals(15, second.skipped);
        assertEquals("up_to_date", second.result);
        assertFalse(second.stateRecovered);
    }

    @Test
    public void contextModelToggleAndLanguageSwitchStageOnlyNeededFiles() throws IOException {
        File dir = tempDir();
        Map<String, byte[]> files = freshFiles();
        String version = "ru.betterkb.mobile:1";

        EngineData.StageResult ruOff = stage(dir, files,
                EngineData.startupGroups("ru", false), version);
        assertFalse(new File(dir, "q6_ru.bin").exists());
        assertEquals(15, ruOff.copied);

        EngineData.StageResult ruOn = stage(dir, files,
                EngineData.startupGroups("ru", true), version);
        assertEquals(16, ruOn.requested);
        assertEquals(1, ruOn.copied);
        assertEquals(15, ruOn.skipped);
        assertTrue(new File(dir, "q6_ru.bin").isFile());
        assertFalse(new File(dir, "q6_en.bin").exists());

        EngineData.StageResult enOn = stage(dir, files,
                EngineData.startupGroups("en", true), version);
        assertEquals(16, enOn.requested);
        assertEquals(3, enOn.copied);
        assertEquals(13, enOn.skipped);
        assertTrue(new File(dir, "en_frequency.txt").isFile());
        assertTrue(new File(dir, "en_frequency.bkdict").isFile());
        assertTrue(new File(dir, "q6_en.bin").isFile());
        assertTrue(new File(dir, "ru_frequency.txt").isFile());
        assertTrue(new File(dir, "q6_ru.bin").isFile());
        assertFalse(new File(dir, "emoji_keywords.tsv").exists());

        EngineData.StageResult emoji = stage(dir, files,
                new LinkedHashSet<>(Arrays.asList(EngineData.GROUP_EMOJI)), version);
        assertEquals(1, emoji.requested);
        assertEquals(1, emoji.copied);
        assertTrue(new File(dir, "emoji_keywords.tsv").isFile());
    }

    @Test
    public void updateCopiesOnlyChangedFilesAndRemovesStaleLegacyNames() throws IOException {
        File dir = tempDir();
        Map<String, byte[]> files = freshFiles();
        String v1 = "ru.betterkb.mobile:1";
        String v2 = "ru.betterkb.mobile:2";
        stage(dir, files, allGroups(), v1);

        File unrelated = new File(dir, "unrelated-user-file.txt");
        Files.write(unrelated.toPath(), "keep".getBytes(StandardCharsets.UTF_8));
        File stale = new File(dir, EngineData.STALE_FILES[0]);
        Files.write(stale.toPath(), "old".getBytes(StandardCharsets.UTF_8));

        Map<String, byte[]> updated = freshFiles();
        updated.put("ru_frequency.txt", "updated-ru-frequency".getBytes(StandardCharsets.UTF_8));
        EngineData.StageResult result = stage(dir, updated, allGroups(), v2);
        assertEquals(1, result.copied);
        assertEquals(19, result.skipped);
        assertEquals(1, result.staleRemoved);
        assertEquals("copied", result.result);
        assertEquals("updated-ru-frequency", new String(
                readBytes(new File(dir, "ru_frequency.txt")), StandardCharsets.UTF_8));
        assertTrue(unrelated.isFile());
        assertFalse(stale.exists());
        assertEquals(v2, new String(readBytes(new File(dir, EngineData.MARKER)),
                StandardCharsets.UTF_8));

        assertTrue(new File(dir, "q6_en.bin").delete());
        EngineData.StageResult repaired = stage(dir, updated, allGroups(), v2);
        assertEquals(1, repaired.copied);
        assertEquals(19, repaired.skipped);
        assertTrue(new File(dir, "q6_en.bin").isFile());
    }

    @Test
    public void missingStateMarkerAdoptsMatchingFilesWithoutRecopy() throws IOException {
        File dir = tempDir();
        Map<String, byte[]> files = freshFiles();
        String version = "ru.betterkb.mobile:1";
        stage(dir, files, allGroups(), version);
        assertTrue(new File(dir, EngineData.STATE_MARKER).delete());
        assertTrue(new File(dir, EngineData.MARKER).delete());

        EngineData.StageResult recovered = stage(dir, files, allGroups(), version);
        assertEquals(0, recovered.copied);
        assertEquals(20, recovered.skipped);
        assertEquals("up_to_date", recovered.result);
        assertTrue(recovered.stateRecovered);
        assertTrue(new File(dir, EngineData.STATE_MARKER).isFile());
        assertEquals(version, new String(readBytes(new File(dir, EngineData.MARKER)),
                StandardCharsets.UTF_8));

        EngineData.StageResult steady = stage(dir, files, allGroups(), version);
        assertEquals(0, steady.copied);
        assertEquals(20, steady.skipped);
        assertFalse(steady.stateRecovered);
    }

    @Test
    public void corruptStateAndPartialFilesRecoverWithoutLeftoverTemps() throws IOException {
        File dir = tempDir();
        Map<String, byte[]> files = freshFiles();
        String version = "ru.betterkb.mobile:1";
        stage(dir, files, EngineData.startupGroups("ru", true), version);

        Files.write(new File(dir, EngineData.STATE_MARKER).toPath(),
                "garbage".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(dir, "ru_frequency.txt").toPath(),
                new byte[]{'x'});
        byte[] themeBytes = files.get("themes.tsv");
        byte[] alteredTheme = themeBytes.clone();
        alteredTheme[0] = (byte) (alteredTheme[0] == 'a' ? 'b' : 'a');
        Files.write(new File(dir, "themes.tsv").toPath(), alteredTheme);
        Files.write(new File(dir, "q6_ru.bin").toPath(), new byte[0]);
        Files.write(new File(dir, "q6_ru.bin.tmp").toPath(), "stale-temp".getBytes(
                StandardCharsets.UTF_8));

        EngineData.StageResult recovered = stage(dir, files,
                EngineData.startupGroups("ru", true), version);
        assertEquals(16, recovered.requested);
        assertEquals(3, recovered.copied);
        assertEquals(13, recovered.skipped);
        assertTrue(recovered.stateRecovered);
        assertTrue(Arrays.equals(files.get("ru_frequency.txt"),
                readBytes(new File(dir, "ru_frequency.txt"))));
        assertTrue(Arrays.equals(files.get("themes.tsv"),
                readBytes(new File(dir, "themes.tsv"))));
        assertTrue(Arrays.equals(files.get("q6_ru.bin"),
                readBytes(new File(dir, "q6_ru.bin"))));
        assertFalse(new File(dir, "q6_ru.bin.tmp").exists());

        EngineData.StageResult steady = stage(dir, files,
                EngineData.startupGroups("ru", true), version);
        assertEquals(0, steady.copied);
        assertEquals(16, steady.skipped);
        assertFalse(steady.stateRecovered);

        Files.write(new File(dir, "ru_frequency.txt").toPath(), new byte[]{'y'});
        EngineData.StageResult truncated = stage(dir, files,
                EngineData.startupGroups("ru", true), version);
        assertEquals(1, truncated.copied);
        assertEquals(15, truncated.skipped);
        assertFalse(truncated.stateRecovered);
    }

    @Test
    public void failedCopyKeepsOldFileAndLogsBoundedFailureMetrics() throws IOException {
        File dir = tempDir();
        Map<String, byte[]> files = freshFiles();
        File out = new File(dir, "ru_frequency.txt");
        Files.write(out.toPath(), "old".getBytes(StandardCharsets.UTF_8));

        String badSha = sha256Hex("not-the-content".getBytes(StandardCharsets.UTF_8));
        StringBuilder manifest = new StringBuilder("betterkb-engine-manifest\t1\n");
        byte[] content = files.get("ru_frequency.txt");
        manifest.append(EngineData.GROUP_DICT_RU).append("\tru_frequency.txt\t")
                .append(content.length).append('\t').append(badSha).append('\n');

        DebugMetrics.configure(true, 64);
        boolean failed = false;
        try {
            stageWithManifest(dir, files, manifest.toString(),
                    new LinkedHashSet<>(Arrays.asList(EngineData.GROUP_DICT_RU)), "v1");
        } catch (IllegalStateException ex) {
            failed = true;
            assertTrue(ex.getMessage().contains("hash_mismatch"));
        }
        assertTrue(failed);
        assertEquals("old", new String(readBytes(out), StandardCharsets.UTF_8));
        assertFalse(new File(dir, "ru_frequency.txt.tmp").exists());
        assertFalse(new File(dir, EngineData.STATE_MARKER).exists());
        assertEquals(1L, DebugMetrics.count("data.stage.failure"));
        assertEquals(1L, DebugMetrics.count("data.stage.fail.hash_mismatch"));

        Map<String, byte[]> missing = freshFiles();
        missing.remove("ru_frequency.txt");
        boolean missingFailed = false;
        try {
            stageWithManifest(dir, missing, manifestText(freshFiles()),
                    new LinkedHashSet<>(Arrays.asList(EngineData.GROUP_DICT_RU)), "v1");
        } catch (IllegalStateException ex) {
            missingFailed = true;
            assertTrue(ex.getMessage().contains("source_missing"));
        }
        assertTrue(missingFailed);
        assertFalse(new File(dir, "ru_frequency.txt.tmp").exists());
    }

    @Test
    public void stageDebugFieldsAndMetricsStayStableAndBounded() throws IOException {
        File dir = tempDir();
        Map<String, byte[]> files = freshFiles();
        DebugMetrics.configure(true, 64);
        EngineData.StageResult result = stage(dir, files,
                EngineData.startupGroups("ru", false), "v1");

        String event = EngineData.formatStageEvent(result);
        assertTrue(event.startsWith("ev=data.stage trigger=test profile=public"));
        assertTrue(event.contains("groups=core,dict_ru,morphology"));
        assertTrue(event.contains("requested=15 copied=15 skipped=0"));
        assertTrue(event.contains("copied_bytes=" + bytesFor(files,
                EngineData.GROUP_CORE, EngineData.GROUP_MORPHOLOGY, EngineData.GROUP_DICT_RU)));
        assertTrue(event.contains("skipped_bytes=0 stale_removed=0 state=ok marker=ok"));
        assertTrue(event.contains(" manifest_ms="));
        assertTrue(event.contains(" state_ms="));
        assertTrue(event.contains(" copy_ms="));
        assertTrue(event.contains(" marker_ms="));
        assertTrue(event.contains("elapsed_ms="));
        assertTrue(event.endsWith("result=copied"));
        assertFalse(event.contains("\n"));

        String session = EngineData.formatStageSession(result);
        assertTrue(session.startsWith("data.stage trigger=test profile=public"));
        assertTrue(session.contains("copied=15 skipped=0"));
        assertTrue(session.endsWith("result=copied"));

        String failure = EngineData.formatFailureEvent("language", "public",
                "q6_ru.bin", "source_missing", 7L);
        assertEquals("ev=data.stage_failed trigger=language profile=public"
                + " file=q6_ru.bin reason=source_missing elapsed_ms=7", failure);

        assertEquals(1L, DebugMetrics.count("data.stage.result.copied"));
        assertEquals(15L, DebugMetrics.sum("data.stage.copied"));
        assertEquals(15L, DebugMetrics.sum("data.stage.requested"));
        assertEquals(1L, DebugMetrics.count("data.stage.copy_ms"));
        assertEquals(1L, DebugMetrics.count("data.stage.marker_ms"));
        assertEquals(1L, DebugMetrics.count("data.stage.state_ms"));
    }
}
