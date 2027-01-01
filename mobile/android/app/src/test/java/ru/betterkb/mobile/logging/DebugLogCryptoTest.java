package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

public class DebugLogCryptoTest {
    private File tempDir;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("bkb-crypto-test").toFile();
    }

    @After
    public void tearDown() throws IOException {
        try (Stream<Path> walk = Files.walk(tempDir.toPath())) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        }
    }

    @Test
    public void encryptDecryptRoundtrip() throws Exception {
        byte[] plain = "secret log text\nстрока 2".getBytes(StandardCharsets.UTF_8);
        char[] pass = "correct horse".toCharArray();
        byte[] encrypted = DebugLogCrypto.encrypt(plain, pass);
        assertTrue(encrypted.length >= DebugLogCrypto.HEADER_LEN + DebugLogCrypto.PAYLOAD_TAG_BYTES);
        assertEquals("BKBLOG1\n", new String(Arrays.copyOf(encrypted, 8), StandardCharsets.US_ASCII));
        assertEquals(DebugLogCrypto.VERSION, encrypted[8] & 0xFF);
        assertArrayEquals(plain, DebugLogCrypto.decrypt(encrypted, pass));
        assertFalse(new String(encrypted, StandardCharsets.ISO_8859_1).contains("secret log text"));
    }

    @Test
    public void wrongPassphraseFails() throws Exception {
        byte[] plain = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] encrypted = DebugLogCrypto.encrypt(plain, "right".toCharArray());
        try {
            DebugLogCrypto.decrypt(encrypted, "wrong".toCharArray());
            fail("wrong passphrase must fail");
        } catch (GeneralSecurityException expected) {
        }
    }

    @Test
    public void saltAndIvAreUniquePerExport() throws Exception {
        byte[] plain = "same".getBytes(StandardCharsets.UTF_8);
        char[] pass = "pass".toCharArray();
        byte[] first = DebugLogCrypto.encrypt(plain, pass);
        byte[] second = DebugLogCrypto.encrypt(plain, pass);
        assertNotEquals(Arrays.hashCode(first), Arrays.hashCode(second));
        byte[] firstSalt = Arrays.copyOfRange(first, 13, 13 + DebugLogCrypto.SALT_LEN);
        byte[] secondSalt = Arrays.copyOfRange(second, 13, 13 + DebugLogCrypto.SALT_LEN);
        assertFalse(Arrays.equals(firstSalt, secondSalt));
        byte[] firstIv = Arrays.copyOfRange(first, 13 + DebugLogCrypto.SALT_LEN, DebugLogCrypto.HEADER_LEN);
        byte[] secondIv = Arrays.copyOfRange(second, 13 + DebugLogCrypto.SALT_LEN, DebugLogCrypto.HEADER_LEN);
        assertFalse(Arrays.equals(firstIv, secondIv));
        assertArrayEquals(plain, DebugLogCrypto.decrypt(first, pass));
        assertArrayEquals(plain, DebugLogCrypto.decrypt(second, pass));
    }

    @Test
    public void tamperedAndTruncatedPayloadsAreRejected() throws Exception {
        byte[] plain = "hello".getBytes(StandardCharsets.UTF_8);
        char[] pass = "pass".toCharArray();
        byte[] encrypted = DebugLogCrypto.encrypt(plain, pass);

        byte[] tamperedCipher = Arrays.copyOf(encrypted, encrypted.length);
        tamperedCipher[tamperedCipher.length - 1] ^= 0x01;
        expectDecryptFailure(tamperedCipher, pass);

        byte[] tamperedSalt = Arrays.copyOf(encrypted, encrypted.length);
        tamperedSalt[13] ^= 0x01;
        expectDecryptFailure(tamperedSalt, pass);

        byte[] tamperedMagic = Arrays.copyOf(encrypted, encrypted.length);
        tamperedMagic[0] ^= 0x01;
        expectDecryptFailure(tamperedMagic, pass);

        byte[] tamperedVersion = Arrays.copyOf(encrypted, encrypted.length);
        tamperedVersion[8] = 2;
        expectDecryptFailure(tamperedVersion, pass);

        byte[] truncated = Arrays.copyOf(encrypted, DebugLogCrypto.HEADER_LEN + 4);
        expectDecryptFailure(truncated, pass);

        try {
            DebugLogCrypto.encrypt(plain, new char[0]);
            fail("empty passphrase must not encrypt");
        } catch (IllegalArgumentException expected) {
        }
        try {
            DebugLogCrypto.decrypt(encrypted, new char[0]);
            fail("empty passphrase must not decrypt");
        } catch (GeneralSecurityException expected) {
        }
    }

    private static void expectDecryptFailure(byte[] data, char[] pass) throws Exception {
        try {
            DebugLogCrypto.decrypt(data, pass);
            fail("tampered payload must fail");
        } catch (GeneralSecurityException expected) {
        }
    }

    @Test
    public void desktopToolDecryptsAndroidCiphertextAndRejectsWrongPass() throws Exception {
        File root = findRepoRoot();
        File java = new File(System.getProperty("java.home"), "bin/java");
        Assume.assumeTrue("tools/LogDecrypt.java not found from " + System.getProperty("user.dir"),
                root != null);
        Assume.assumeTrue("java binary missing", java.isFile());
        File tool = new File(root, "tools/LogDecrypt.java");
        byte[] plain = "zip-like bytes\n".getBytes(StandardCharsets.UTF_8);
        byte[] encrypted = DebugLogCrypto.encrypt(plain, "owner-pass".toCharArray());
        File encFile = new File(tempDir, "share.zip.enc");
        File outFile = new File(tempDir, "share.zip");
        Files.write(encFile.toPath(), encrypted);

        ProcessResult ok = runTool(java, tool, encFile, "owner-pass", outFile);
        assertEquals("tool failed: " + ok.output, 0, ok.exit);
        assertArrayEquals(plain, Files.readAllBytes(outFile.toPath()));

        File wrongOut = new File(tempDir, "wrong.zip");
        ProcessResult wrong = runTool(java, tool, encFile, "nope", wrongOut);
        assertNotEquals(0, wrong.exit);
        assertFalse(wrongOut.exists());
        assertFalse(wrong.output.contains("owner-pass"));
    }

    private static final class ProcessResult {
        final int exit;
        final String output;

        ProcessResult(int exit, String output) {
            this.exit = exit;
            this.output = output;
        }
    }

    private static ProcessResult runTool(File java, File tool, File input, String pass, File output)
            throws Exception {
        ProcessBuilder builder = new ProcessBuilder(java.getAbsolutePath(), tool.getAbsolutePath(),
                input.getAbsolutePath(), pass, output.getAbsolutePath());
        builder.redirectErrorStream(true);
        Process process = builder.start();
        byte[] stream = process.getInputStream().readAllBytes();
        boolean finished = process.waitFor(60, TimeUnit.SECONDS);
        if (!finished) process.destroyForcibly();
        assertTrue("decrypt tool timed out", finished);
        return new ProcessResult(process.exitValue(), new String(stream, StandardCharsets.UTF_8));
    }

    private static File findRepoRoot() {
        File dir = new File(System.getProperty("user.dir", ".")).getAbsoluteFile();
        for (int i = 0; i < 8 && dir != null; i++) {
            if (new File(dir, "tools/LogDecrypt.java").isFile()) return dir;
            dir = dir.getParentFile();
        }
        return null;
    }
}
