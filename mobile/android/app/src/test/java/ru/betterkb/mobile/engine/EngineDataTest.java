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

public class EngineDataTest {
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
                "ru_frequency.txt", "en_frequency.txt", "emoji_rules.tsv",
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
}
