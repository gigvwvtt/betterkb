import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Owner-side decryptor for betterkb debug log archives.
 * Format matches mobile DebugLogCrypto: magic "BKBLOG1\n", version 1,
 * PBKDF2-HMAC-SHA256 iteration count (4-byte big-endian), 16-byte salt,
 * 12-byte IV, then AES-256-GCM ciphertext+tag. The 41-byte header is AAD.
 *
 * Usage: java tools/LogDecrypt.java <enc-file> <passphrase> <out-file>
 */
public final class LogDecrypt {
    private static final String MAGIC = "BKBLOG1\n";
    private static final byte[] MAGIC_BYTES = MAGIC.getBytes(StandardCharsets.US_ASCII);
    private static final int VERSION = 1;
    private static final int SALT_LEN = 16;
    private static final int IV_LEN = 12;
    private static final int HEADER_LEN = 8 + 1 + 4 + SALT_LEN + IV_LEN;
    private static final int TAG_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final int TAG_BITS = 128;
    private static final int MIN_ITERATIONS = 10_000;
    private static final int MAX_ITERATIONS = 5_000_000;

    private LogDecrypt() {}

    public static void main(String[] args) {
        if (args.length != 3) {
            System.err.println("usage: java tools/LogDecrypt.java <enc-file> <passphrase> <out-file>");
            System.exit(2);
        }
        File input = new File(args[0]);
        String passphrase = args[1];
        File output = new File(args[2]);
        try {
            byte[] data = Files.readAllBytes(input.toPath());
            byte[] plain = decrypt(data, passphrase.toCharArray());
            Files.write(output.toPath(), plain);
            Arrays.fill(plain, (byte) 0);
            System.out.println("decrypted bytes=" + output.length() + " out=" + output.getPath());
        } catch (GeneralSecurityException ex) {
            System.err.println("decrypt failed: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
            System.exit(3);
        } catch (IOException ex) {
            System.err.println("io failed: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
            System.exit(4);
        }
    }

    static byte[] decrypt(byte[] data, char[] passphrase) throws GeneralSecurityException {
        if (data == null) throw new GeneralSecurityException("missing payload");
        if (data.length < HEADER_LEN + TAG_BYTES) throw new GeneralSecurityException("truncated payload");
        for (int i = 0; i < MAGIC_BYTES.length; i++) {
            if (data[i] != MAGIC_BYTES[i]) throw new GeneralSecurityException("bad magic");
        }
        int version = data[8] & 0xFF;
        if (version != VERSION) throw new GeneralSecurityException("unsupported version");
        int iterations = ByteBuffer.wrap(data, 9, 4).getInt();
        if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
            throw new GeneralSecurityException("invalid iterations");
        }
        byte[] salt = Arrays.copyOfRange(data, 13, 13 + SALT_LEN);
        byte[] iv = Arrays.copyOfRange(data, 13 + SALT_LEN, HEADER_LEN);
        byte[] header = Arrays.copyOf(data, HEADER_LEN);
        PBEKeySpec spec = new PBEKeySpec(passphrase, salt, iterations, KEY_BITS);
        byte[] key;
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            key = factory.generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(header);
            return cipher.doFinal(data, HEADER_LEN, data.length - HEADER_LEN);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }
}
