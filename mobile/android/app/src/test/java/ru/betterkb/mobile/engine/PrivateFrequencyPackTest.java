package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;

public class PrivateFrequencyPackTest {
    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void languageNamesAndNormalizationAreStable() {
        assertEquals("ru", PrivateFrequencyPack.normalizeLanguage(null));
        assertEquals("ru", PrivateFrequencyPack.normalizeLanguage("ru-RU"));
        assertEquals("en", PrivateFrequencyPack.normalizeLanguage(" EN-us "));
        assertEquals("RU", PrivateFrequencyPack.displayCode("ru"));
        assertEquals("EN", PrivateFrequencyPack.displayCode("en-US"));
        assertEquals("ru_frequency.user.txt", PrivateFrequencyPack.fileName("ru"));
        assertEquals("en_frequency.user.txt", PrivateFrequencyPack.fileName("en"));
        assertEquals("ru_frequency.user.meta", PrivateFrequencyPack.metaName("ru"));
        assertEquals("en_frequency.user.bkdict", PrivateFrequencyPack.companionName("en"));
    }

    @Test
    public void validRussianAndEnglishListsAcceptBomCommentsTabsAndHyphen() {
        String ru = "\uFEFF# frequent words\r\n\r\n"
                + "привет 100\r\n"
                + "мир\t50\n"
                + "кто-то 7\n"
                + "  ещё 3  \n";
        PrivateFrequencyPack.Result ruResult = PrivateFrequencyPack.validate(utf8(ru), "ru");
        assertEquals(PrivateFrequencyPack.Status.OK, ruResult.status);
        assertEquals(4, ruResult.words);
        assertEquals(utf8(ru).length, ruResult.bytes);

        String en = "hello 100\nworld\t50\n# comment\n\nselfcheck 1\n";
        PrivateFrequencyPack.Result enResult = PrivateFrequencyPack.validate(utf8(en), "en");
        assertEquals(PrivateFrequencyPack.Status.OK, enResult.status);
        assertEquals(3, enResult.words);
        assertEquals(PrivateFrequencyPack.Status.OK, PrivateFrequencyPack.validate(
                utf8("word 0\nMAX 9223372036854775807\n"), "en").status);
    }

    @Test
    public void wrongLanguageIsRejectedBeforeFormat() {
        assertEquals(PrivateFrequencyPack.Status.WRONG_LANGUAGE,
                PrivateFrequencyPack.validate(utf8("hello 10\n"), "ru").status);
        assertEquals(PrivateFrequencyPack.Status.WRONG_LANGUAGE,
                PrivateFrequencyPack.validate(utf8("привет 10\n"), "en").status);
        assertEquals(PrivateFrequencyPack.Status.INVALID_FORMAT,
                PrivateFrequencyPack.validate(utf8("hello-привет 10\n"), "en").status);
        assertEquals(PrivateFrequencyPack.Status.WRONG_LANGUAGE,
                PrivateFrequencyPack.validate(utf8("привет 10\nhello 20\n"), "ru").status);
    }

    @Test
    public void formatErrorsReportTheLineAndRejectBadWordsOrCounts() {
        assertEquals(PrivateFrequencyPack.Status.INVALID_FORMAT,
                PrivateFrequencyPack.validate(utf8("привет\n"), "ru").status);
        PrivateFrequencyPack.Result missing = PrivateFrequencyPack.validate(
                utf8("# comment\nпривет 10\nмир\n"), "ru");
        assertEquals(PrivateFrequencyPack.Status.INVALID_FORMAT, missing.status);
        assertEquals(3, missing.line);
        assertEquals("missing_count", missing.detail);

        PrivateFrequencyPack.Result badCount = PrivateFrequencyPack.validate(
                utf8("привет 10\nмир 1.5\n"), "ru");
        assertEquals(PrivateFrequencyPack.Status.INVALID_FORMAT, badCount.status);
        assertEquals(2, badCount.line);
        assertEquals("bad_count", badCount.detail);

        for (String word : new String[]{"-мир", "мир-", "кто--то", "мир!", "1мир", "мир2"}) {
            assertEquals("word " + word, PrivateFrequencyPack.Status.INVALID_FORMAT,
                    PrivateFrequencyPack.validate(utf8(word + " 1\n"), "ru").status);
        }
        for (String word : new String[]{"hello-world", "hello!", "hello2", "'hello"}) {
            assertEquals("word " + word, PrivateFrequencyPack.Status.INVALID_FORMAT,
                    PrivateFrequencyPack.validate(utf8(word + " 1\n"), "en").status);
        }
        assertEquals(PrivateFrequencyPack.Status.INVALID_FORMAT,
                PrivateFrequencyPack.validate(utf8("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa 1\n"),
                        "en").status);
        assertEquals(PrivateFrequencyPack.Status.OK,
                PrivateFrequencyPack.validate(utf8("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa 1\n"),
                        "en").status);
    }

    @Test
    public void emptyFilesUnsupportedContainersAndNoWordsHaveClearStatuses() {
        assertEquals(PrivateFrequencyPack.Status.EMPTY,
                PrivateFrequencyPack.validate(new byte[0], "ru").status);
        assertEquals(PrivateFrequencyPack.Status.NO_WORDS,
                PrivateFrequencyPack.validate(utf8("# only comment\n\n"), "ru").status);
        assertEquals(PrivateFrequencyPack.Status.UNSUPPORTED_ZIP,
                PrivateFrequencyPack.validate(new byte[]{'P', 'K', 3, 4, 0}, "ru").status);
        assertEquals(PrivateFrequencyPack.Status.UNSUPPORTED_ZIP,
                PrivateFrequencyPack.validate(new byte[]{'P', 'K', 5, 6, 0}, "en").status);
        assertEquals(PrivateFrequencyPack.Status.UNSUPPORTED_BINARY,
                PrivateFrequencyPack.validate(utf8("BKD1rest"), "ru").status);
        assertEquals(PrivateFrequencyPack.Status.UNSUPPORTED_BINARY,
                PrivateFrequencyPack.validate(utf8("BKD2rest"), "en").status);
        assertEquals(PrivateFrequencyPack.Status.NOT_TEXT,
                PrivateFrequencyPack.validate(new byte[]{(byte) 0xFF, (byte) 0xFE}, "ru").status);
        assertEquals(PrivateFrequencyPack.Status.NOT_TEXT,
                PrivateFrequencyPack.validate(utf8("привет 1\u0000\n"), "ru").status);
    }

    @Test
    public void readIsBoundedAndDoesNotTrustStreamLength() {
        final long max = PrivateFrequencyPack.MAX_BYTES;
        InputStream oversized = new InputStream() {
            private long sent = 0L;

            @Override
            public int read() {
                if (sent > max) return -1;
                sent++;
                return 'a';
            }

            @Override
            public int read(byte[] b, int off, int len) {
                if (sent > max) return -1;
                int n = (int) Math.min(len, max + 1 - sent);
                Arrays.fill(b, off, off + n, (byte) 'a');
                sent += n;
                return n;
            }
        };
        PrivateFrequencyPack.ReadResult tooLarge = PrivateFrequencyPack.read(oversized, "en");
        assertEquals(PrivateFrequencyPack.Status.TOO_LARGE, tooLarge.result.status);
        assertEquals(null, tooLarge.data);
        assertTrue(tooLarge.result.bytes > max);

        PrivateFrequencyPack.ReadResult ok = PrivateFrequencyPack.read(
                new ByteArrayInputStream(utf8("hello 5\n")), "en");
        assertEquals(PrivateFrequencyPack.Status.OK, ok.result.status);
        assertNotNull(ok.data);
        assertEquals(5, ok.result.words);

        PrivateFrequencyPack.ReadResult missing = PrivateFrequencyPack.read(null, "en");
        assertEquals(PrivateFrequencyPack.Status.READ_ERROR, missing.result.status);
        assertEquals("null_stream", missing.result.detail);
    }

    @Test
    public void readPropagatesStreamFailuresAsReadError() {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("boom");
            }
        };
        PrivateFrequencyPack.ReadResult result = PrivateFrequencyPack.read(broken, "ru");
        assertEquals(PrivateFrequencyPack.Status.READ_ERROR, result.result.status);
        assertEquals("IOException", result.result.detail);
        assertEquals(null, result.data);
    }

    @Test
    public void storeInstallsReadsReplacesRemovesAndRestores() throws IOException {
        Path root = Files.createTempDirectory("bkb-private-pack");
        try {
            File dataDir = PrivateFrequencyPackStore.dataDir(root.toFile());
            assertEquals(new File(root.toFile(), "engine-data"), dataDir);
            assertFalse(PrivateFrequencyPackStore.read(dataDir, "ru").installed);

            byte[] first = utf8("привет 100\nмир 50\n");
            PrivateFrequencyPack.Result firstValidation =
                    PrivateFrequencyPack.validate(first, "ru");
            String firstSha = PrivateFrequencyPack.sha256(first);
            PrivateFrequencyPackStore.Previous noPrevious =
                    PrivateFrequencyPackStore.install(dataDir, "ru", first, firstValidation,
                            firstSha);
            assertFalse(noPrevious.hadInstalledPack());
            assertTrue(new File(dataDir, PrivateFrequencyPack.RU_FILE).isFile());
            PrivateFrequencyPackStore.Info firstInfo = PrivateFrequencyPackStore.read(dataDir,
                    "ru");
            assertTrue(firstInfo.installed);
            assertEquals(2, firstInfo.words);
            assertEquals(first.length, firstInfo.bytes);
            assertEquals(firstSha, firstInfo.sha256);
            assertFalse(PrivateFrequencyPackStore.read(dataDir, "en").installed);
            assertEquals("betterkb-private-pack\t1",
                    Files.readAllLines(new File(dataDir, PrivateFrequencyPack.RU_META).toPath(),
                            StandardCharsets.UTF_8).get(0));

            File companion = new File(dataDir, PrivateFrequencyPack.RU_COMPANION);
            Files.write(companion.toPath(), new byte[]{1, 2, 3});
            byte[] second = utf8("другой 900\n");
            PrivateFrequencyPack.Result secondValidation =
                    PrivateFrequencyPack.validate(second, "ru");
            String secondSha = PrivateFrequencyPack.sha256(second);
            PrivateFrequencyPackStore.Previous previous =
                    PrivateFrequencyPackStore.install(dataDir, "ru", second, secondValidation,
                            secondSha);
            assertTrue(previous.hadInstalledPack());
            assertFalse(companion.exists());
            assertEquals(1, PrivateFrequencyPackStore.read(dataDir, "ru").words);

            previous.restore();
            assertTrue(companion.exists());
            assertEquals(2, PrivateFrequencyPackStore.read(dataDir, "ru").words);
            assertEquals(firstSha, PrivateFrequencyPackStore.read(dataDir, "ru").sha256);

            PrivateFrequencyPackStore.Previous beforeRemove =
                    PrivateFrequencyPackStore.remove(dataDir, "ru");
            assertTrue(beforeRemove.hadInstalledPack());
            assertFalse(PrivateFrequencyPackStore.read(dataDir, "ru").installed);
            assertFalse(new File(dataDir, PrivateFrequencyPack.RU_FILE).exists());
            assertFalse(new File(dataDir, PrivateFrequencyPack.RU_META).exists());
            beforeRemove.restore();
            assertTrue(PrivateFrequencyPackStore.read(dataDir, "ru").installed);
            assertEquals(2, PrivateFrequencyPackStore.read(dataDir, "ru").words);

            PrivateFrequencyPackStore.remove(dataDir, "ru");
            PrivateFrequencyPackStore.remove(dataDir, "ru");
            assertFalse(PrivateFrequencyPackStore.read(dataDir, "ru").installed);
        } finally {
            deleteTree(root);
        }
    }

    @Test
    public void storeRejectsInvalidInputAndHandlesCorruptMetadata() throws IOException {
        Path root = Files.createTempDirectory("bkb-private-pack-meta");
        try {
            File dataDir = PrivateFrequencyPackStore.dataDir(root.toFile());
            byte[] data = utf8("hello 5\n");
            PrivateFrequencyPack.Result rejected = PrivateFrequencyPack.validate(
                    utf8("123 5\n"), "en");
            boolean threw = false;
            try {
                PrivateFrequencyPackStore.install(dataDir, "en", data, rejected, "sha");
            } catch (IllegalArgumentException ex) {
                threw = true;
            }
            assertTrue(threw);

            PrivateFrequencyPack.Result valid = PrivateFrequencyPack.validate(data, "en");
            PrivateFrequencyPackStore.install(dataDir, "en", data, valid,
                    PrivateFrequencyPack.sha256(data));
            File meta = new File(dataDir, PrivateFrequencyPack.EN_META);
            Files.write(meta.toPath(), "broken\nwords=nope\nbytes=999\n".getBytes(
                    StandardCharsets.UTF_8));
            PrivateFrequencyPackStore.Info info = PrivateFrequencyPackStore.read(dataDir, "en");
            assertTrue(info.installed);
            assertEquals(data.length, info.bytes);
            assertEquals(0, info.words);
            assertEquals("", info.sha256);
        } finally {
            deleteTree(root);
        }
    }

    @Test
    public void validStoreFileSurvivesPublicDataStagingList() {
        String joined = String.join("\n", Arrays.asList(EngineData.FILES));
        assertFalse(joined.contains(PrivateFrequencyPack.RU_FILE));
        assertFalse(joined.contains(PrivateFrequencyPack.EN_FILE));
        assertFalse(joined.contains(PrivateFrequencyPack.RU_META));
        assertFalse(joined.contains(PrivateFrequencyPack.EN_META));
        assertTrue(PrivateFrequencyPack.sha256(utf8("hello 1\n")).length() == 64);
    }

    private static void deleteTree(Path root) throws IOException {
        if (root == null || !Files.exists(root)) return;
        try (java.util.stream.Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        }
    }
}
