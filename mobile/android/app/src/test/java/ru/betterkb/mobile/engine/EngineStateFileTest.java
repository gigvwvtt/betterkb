package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class EngineStateFileTest {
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
    public void missingFileReadsNull() throws IOException {
        Path dir = Files.createTempDirectory("bkb-state-missing");
        try {
            EngineStateFile store = new EngineStateFile(new File(dir.toFile(), "state.txt").getAbsoluteFile());
            assertFalse(store.exists());
            assertNull(store.read());
        } finally {
            deleteTree(dir);
        }
    }

    @Test
    public void writeCreatesParentAndReplacesContentWithoutLeavingTempFile() throws IOException {
        Path dir = Files.createTempDirectory("bkb-state-write");
        try {
            File file = new File(new File(dir.toFile(), "nested"), "state.txt");
            EngineStateFile store = new EngineStateFile(file);
            store.write("first \u043f\u0440\u0438\u0432\u0435\u0442");
            assertTrue(store.exists());
            assertEquals("first \u043f\u0440\u0438\u0432\u0435\u0442", store.read());
            store.write("second");
            assertEquals("second", store.read());
            assertFalse(new File(file.getParentFile(), "state.txt.tmp").exists());
        } finally {
            deleteTree(dir);
        }
    }

    @Test
    public void readHandlesEmptyFile() throws IOException {
        Path dir = Files.createTempDirectory("bkb-state-empty");
        try {
            File file = new File(dir.toFile(), "state.txt");
            Files.write(file.toPath(), new byte[0]);
            EngineStateFile store = new EngineStateFile(file);
            assertTrue(store.exists());
            assertEquals("", store.read());
        } finally {
            deleteTree(dir);
        }
    }

    @Test
    public void readDataHintsFindsTopSettingsAndLanguage() throws IOException {
        Path dir = Files.createTempDirectory("bkb-state-hints");
        try {
            File file = new File(dir.toFile(), "state.txt");
            String state = "betterkb-state\t1\n"
                    + "setting\tautoCapsBox\t0\n"
                    + "setting\tcontext_model\t0\n"
                    + "setting\tnext_word_predictions\t1\n"
                    + "string\ttheme\tfresh\n"
                    + "string\tlanguage\ten\n"
                    + "ru_user_begin\n"
                    + "ru_user\tignored\tignored\n";
            Files.write(file.toPath(), state.getBytes(StandardCharsets.UTF_8));
            EngineStateFile.DataHints hints = new EngineStateFile(file).readDataHints();
            assertEquals("en", hints.language);
            assertEquals(Boolean.FALSE, hints.contextModel);

            Files.write(file.toPath(), ("betterkb-state\t1\n"
                    + "string\tlanguage\tru\n").getBytes(StandardCharsets.UTF_8));
            EngineStateFile.DataHints defaults = new EngineStateFile(file).readDataHints();
            assertEquals("ru", defaults.language);
            assertNull(defaults.contextModel);

            EngineStateFile.DataHints missing =
                    new EngineStateFile(new File(dir.toFile(), "absent.txt")).readDataHints();
            assertNull(missing.language);
            assertNull(missing.contextModel);
        } finally {
            deleteTree(dir);
        }
    }

    @Test
    public void readDecodesUtf8() throws IOException {
        Path dir = Files.createTempDirectory("bkb-state-utf8");
        try {
            File file = new File(dir.toFile(), "state.txt");
            String text = "\u041f\u0440\u0438\u0432\u0435\u0442 \ud83d\ude00";
            Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
            assertEquals(text, new EngineStateFile(file).read());
        } finally {
            deleteTree(dir);
        }
    }
}
