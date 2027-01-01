package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class DataProfileTest {
    private final List<Path> tempDirs = new ArrayList<>();

    @After
    public void cleanup() throws IOException {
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

    private File tempDir(String prefix) throws IOException {
        Path dir = Files.createTempDirectory(prefix);
        tempDirs.add(dir);
        return dir.toFile();
    }

    private File privateDir(boolean ru, boolean en) throws IOException {
        File dir = tempDir("bkb-private-");
        if (ru) write(new File(dir, "ru_swipe_frequency.txt"), "привет 10\n");
        if (en) write(new File(dir, "en_50k.txt"), "hello 10\n");
        return dir;
    }

    private static void write(File file, String text) throws IOException {
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void releaseForcesPublicAndIgnoresEveryOverride() throws IOException {
        File valid = privateDir(true, true);
        DataProfile.Resolution res = DataProfile.resolve(false, "private", "private",
                "private", "intent", valid);
        assertEquals(DataProfile.PUBLIC, res.active);
        assertEquals(DataProfile.SOURCE_RELEASE, res.source);
        assertEquals(DataProfile.REASON_RELEASE, res.reason);
        assertFalse(res.fallback);
        assertFalse(res.isPrivate());
        assertEquals(DataProfile.PUBLIC, DataProfile.resolve(false, null, null, null, null, null).active);
    }

    @Test
    public void debugDefaultsToPublic() {
        DataProfile.Resolution res = DataProfile.resolve(true, null, null, null, null, null);
        assertEquals(DataProfile.PUBLIC, res.active);
        assertEquals(DataProfile.SOURCE_DEFAULT, res.source);
        assertEquals(DataProfile.REASON_OK, res.reason);
        assertFalse(res.fallback);
    }

    @Test
    public void debugUsesPersistedPrivateProfileWhenDataPresent() throws IOException {
        File valid = privateDir(true, true);
        DataProfile.Resolution res = DataProfile.resolve(true, "private", null, null, null, valid);
        assertEquals(DataProfile.PRIVATE, res.active);
        assertEquals(DataProfile.SOURCE_PREF, res.source);
        assertEquals(DataProfile.REASON_OK, res.reason);
        assertTrue(res.isPrivate());
        assertFalse(res.fallback);
    }

    @Test
    public void debugIntentAndEnvOverridesBeatPersistedPreference() throws IOException {
        File valid = privateDir(true, true);
        DataProfile.Resolution intent = DataProfile.resolve(true, "public", null,
                "private", "intent", valid);
        assertEquals(DataProfile.PRIVATE, intent.active);
        assertEquals(DataProfile.SOURCE_INTENT, intent.source);

        DataProfile.Resolution env = DataProfile.resolve(true, "private", "public",
                null, null, valid);
        assertEquals(DataProfile.PUBLIC, env.active);
        assertEquals(DataProfile.SOURCE_ENV, env.source);

        DataProfile.Resolution envPrivate = DataProfile.resolve(true, "public",
                "private", null, null, valid);
        assertEquals(DataProfile.PRIVATE, envPrivate.active);
        assertEquals(DataProfile.SOURCE_ENV, envPrivate.source);
    }

    @Test
    public void missingPrivateDirectoryFallsBackToPublic() throws IOException {
        File missing = new File(tempDir("bkb-private-missing-"), "absent");
        DataProfile.Resolution res = DataProfile.resolve(true, "private", null, null, null, missing);
        assertEquals(DataProfile.PUBLIC, res.active);
        assertEquals(DataProfile.PRIVATE, res.requested);
        assertEquals(DataProfile.SOURCE_PREF, res.source);
        assertEquals(DataProfile.REASON_PRIVATE_DIR_MISSING, res.reason);
        assertTrue(res.fallback);
        assertFalse(res.isPrivate());
    }

    @Test
    public void incompletePrivateDirectoryFallsBackToPublicWithMissingDetail() throws IOException {
        File partial = privateDir(true, false);
        DataProfile.Resolution res = DataProfile.resolve(true, "private", null, null, null, partial);
        assertEquals(DataProfile.PUBLIC, res.active);
        assertEquals(DataProfile.REASON_PRIVATE_INCOMPLETE, res.reason);
        assertTrue(res.fallback);
        assertTrue(res.detail.contains("en_dictionary"));
        assertFalse(res.detail.contains("ru_dictionary"));
    }

    @Test
    public void olderAliasNormalizesToPrivateAndSupportsModernFilenames() throws IOException {
        assertEquals(DataProfile.PRIVATE, DataProfile.normalize("legacy"));
        assertEquals(DataProfile.PRIVATE, DataProfile.normalize(" PRIVATE "));
        assertEquals(DataProfile.PUBLIC, DataProfile.normalize("public"));
        File dir = tempDir("bkb-private-public-names-");
        write(new File(dir, "ru_frequency.txt"), "привет\t10\n");
        write(new File(dir, "en_frequency.txt"), "hello\t10\n");
        DataProfile.Resolution res = DataProfile.resolve(true, "legacy", null, null, null, dir);
        assertEquals(DataProfile.PRIVATE, res.active);
        assertEquals(DataProfile.REASON_OK, res.reason);
    }

    @Test
    public void invalidPersistedValueFallsBackToPublicWithReason() {
        DataProfile.Resolution res = DataProfile.resolve(true, "something-else", null, null, null, null);
        assertEquals(DataProfile.PUBLIC, res.active);
        assertEquals(DataProfile.REASON_INVALID_REQUESTED, res.reason);
        assertTrue(res.fallback);
    }

    @Test
    public void publicStagingPolicySkipsPrivateAndUsesPublicForReleaseAndFallback() throws IOException {
        File valid = privateDir(true, true);
        DataProfile.Resolution release = DataProfile.resolve(false, "private", "private",
                "private", "intent", valid);
        assertTrue(EngineData.stagesPublicFiles(release));
        DataProfile.Resolution privateActive = DataProfile.resolve(true, "private", null,
                null, null, valid);
        assertFalse(EngineData.stagesPublicFiles(privateActive));
        DataProfile.Resolution fallback = privateActive.fallbackPublic(
                DataProfile.REASON_ENGINE_OPEN_FAILED, "dir=private");
        assertTrue(EngineData.stagesPublicFiles(fallback));
    }

    @Test
    public void engineOpenFallbackKeepsRequestedProfileAndSource() throws IOException {
        File valid = privateDir(true, true);
        DataProfile.Resolution initial = DataProfile.resolve(true, "private", null, null, null, valid);
        DataProfile.Resolution fallback = initial.fallbackPublic(
                DataProfile.REASON_ENGINE_OPEN_FAILED, "dir=private");
        assertEquals(DataProfile.PUBLIC, fallback.active);
        assertEquals(DataProfile.PRIVATE, fallback.requested);
        assertEquals(DataProfile.SOURCE_PREF, fallback.source);
        assertEquals(DataProfile.REASON_ENGINE_OPEN_FAILED, fallback.reason);
        assertTrue(fallback.fallback);
        assertFalse(fallback.isPrivate());
    }
}
