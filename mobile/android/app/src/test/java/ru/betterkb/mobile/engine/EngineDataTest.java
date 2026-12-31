package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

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
}
