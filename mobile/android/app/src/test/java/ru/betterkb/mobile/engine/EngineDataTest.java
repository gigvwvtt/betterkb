package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class EngineDataTest {
    private static File repoRoot() {
        File dir = new File(System.getProperty("user.dir")).getAbsoluteFile();
        while (dir != null) {
            if (new File(dir, "data/public/manifest.json").isFile()) return dir;
            dir = dir.getParentFile();
        }
        throw new AssertionError("repository root not found from " + System.getProperty("user.dir"));
    }

    private static void write(File file, String text) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) assertTrue(parent.mkdirs());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static void deleteTree(Path path) throws IOException {
        if (path == null || !Files.exists(path)) return;
        try (java.util.stream.Stream<Path> walk = Files.walk(path)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        }
    }

    @Test
    public void dataCurrentRequiresMatchingMarkerAndAllNonEmptyFiles() throws IOException {
        Path dir = Files.createTempDirectory("bkb-data-current");
        try {
            File root = dir.toFile();
            String version = "ru.betterkb.mobile:1";
            assertFalse(EngineData.dataCurrent(root, version));

            write(new File(root, EngineData.MARKER), version);
            assertFalse(EngineData.dataCurrent(root, version));

            for (String name : EngineData.FILES) {
                if (name.equals(EngineData.FILES[0])) continue;
                write(new File(root, name), "data");
            }
            write(new File(root, EngineData.FILES[0]), "");
            assertFalse("empty file must invalidate data", EngineData.dataCurrent(root, version));

            write(new File(root, EngineData.FILES[0]), "data");
            assertTrue(EngineData.dataCurrent(root, version));
            assertFalse("version change must invalidate data", EngineData.dataCurrent(root, "ru.betterkb.mobile:2"));
        } finally {
            deleteTree(dir);
        }
    }

    @Test
    public void filesListStagesPublicPackAndNoNonPublicAssets() {
        String joined = String.join("\n", Arrays.asList(EngineData.FILES));
        for (String required : new String[]{
                "ru_frequency.txt", "en_frequency.txt",
                "ru_frequency.bkdict", "en_frequency.bkdict", "emoji_rules.tsv",
                "emoji_keywords.tsv", "themes.tsv", "chameleon.tsv", "extensions.tsv",
                "ru_engine_junk.txt", "languages.tsv", "lang_packs.txt",
                "open_morphology/ru_rules.tsv", "open_morphology/en_lexicon.bin",
                "q6_ru.bin", "q6_en.bin"}) {
            assertTrue("missing staged public file " + required, joined.contains(required));
        }
        for (String forbidden : new String[]{
                "ru_swipe_frequency.txt", "en_50k.txt", "ru_next_words.bin",
                "en_nwpv3.idx", "fleksy-emojis.json", "extensions.json", "chameleon.json",
                "jet/", "ml/"}) {
            assertFalse("non-public asset must not be staged: " + forbidden, joined.contains(forbidden));
        }
        assertEquals("engine-data", EngineData.PUBLIC_DIR);
    }

    @Test
    public void generatedManifestCoversEveryStagedEngineFileAndGroup() throws IOException {
        File root = repoRoot();
        File manifestFile = new File(root,
                "mobile/android/app/build/generated/engineManifest/data/engine_manifest.tsv");
        assertTrue("generated engine manifest missing", manifestFile.isFile());
        String text = new String(Files.readAllBytes(manifestFile.toPath()),
                StandardCharsets.UTF_8);
        EngineDataManifest manifest = EngineDataManifest.parse(text);
        Set<String> paths = new HashSet<>();
        for (EngineDataManifest.Entry entry : manifest.entries()) {
            assertTrue("duplicate manifest path " + entry.path, paths.add(entry.path));
            File staged = new File(root,
                    "mobile/android/app/src/main/assets/data/" + entry.path);
            assertTrue("staged file missing for manifest entry " + entry.path,
                    staged.isFile());
            assertEquals("manifest size mismatch for " + entry.path,
                    staged.length(), entry.bytes);
            assertTrue("empty manifest hash for " + entry.path,
                    entry.sha256.length() == 64);
        }
        assertEquals(new HashSet<>(Arrays.asList(EngineData.FILES)), paths);
        assertEquals(new HashSet<>(Arrays.asList(
                EngineData.GROUP_CORE, EngineData.GROUP_MORPHOLOGY,
                EngineData.GROUP_DICT_RU, EngineData.GROUP_DICT_EN,
                EngineData.GROUP_Q6_RU, EngineData.GROUP_Q6_EN,
                EngineData.GROUP_EMOJI)), manifest.groups());
        assertEquals(EngineData.GROUP_Q6_RU, manifest.entry("q6_ru.bin").group);
        assertEquals(EngineData.GROUP_Q6_EN, manifest.entry("q6_en.bin").group);
        assertEquals(EngineData.GROUP_DICT_RU, manifest.entry("ru_frequency.txt").group);
        assertEquals(EngineData.GROUP_DICT_EN, manifest.entry("en_frequency.txt").group);
        assertEquals(EngineData.GROUP_DICT_RU, manifest.entry("ru_frequency.bkdict").group);
        assertEquals(EngineData.GROUP_DICT_EN, manifest.entry("en_frequency.bkdict").group);
        assertEquals(EngineData.GROUP_EMOJI, manifest.entry("emoji_keywords.tsv").group);
        assertEquals(EngineData.GROUP_MORPHOLOGY,
                manifest.entry("open_morphology/ru_lexicon.bin").group);
        assertEquals(EngineData.GROUP_CORE, manifest.entry("themes.tsv").group);
    }
}
