package ru.betterkb.mobile.logging;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Authenticated encryption for exported debug archives:
 * AES-256-GCM with a random 16-byte salt and 12-byte IV, key derived with
 * PBKDF2-HMAC-SHA256. Header layout (big-endian):
 * magic "BKBLOG1\n" (8) | version (1) | iterations (4) | salt (16) | iv (12),
 * followed by GCM ciphertext and 16-byte tag. The header is used as AAD.
 */
public final class DebugLogCrypto {
    public static final String MAGIC = "BKBLOG1\n";
    public static final int VERSION = 1;
    public static final int KDF_ITERATIONS = 200_000;
    public static final int SALT_LEN = 16;
    public static final int IV_LEN = 12;
    public static final int KEY_BITS = 256;
    public static final int TAG_BITS = 128;
    public static final int PAYLOAD_TAG_BYTES = TAG_BITS / 8;
    public static final int HEADER_LEN = 8 + 1 + 4 + SALT_LEN + IV_LEN;
    public static final int MIN_ITERATIONS = 10_000;
    public static final int MAX_ITERATIONS = 5_000_000;
    private static final byte[] MAGIC_BYTES = MAGIC.getBytes(StandardCharsets.US_ASCII);

    private DebugLogCrypto() {}

    public static byte[] encrypt(byte[] plaintext, char[] passphrase) throws GeneralSecurityException {
        if (plaintext == null) throw new IllegalArgumentException("plaintext");
        if (passphrase == null || passphrase.length == 0) {
            throw new IllegalArgumentException("empty passphrase");
        }
        byte[] salt = new byte[SALT_LEN];
        byte[] iv = new byte[IV_LEN];
        SecureRandom random = new SecureRandom();
        random.nextBytes(salt);
        random.nextBytes(iv);
        byte[] header = header(VERSION, KDF_ITERATIONS, salt, iv);
        byte[] key = deriveKey(passphrase, salt, KDF_ITERATIONS);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(header);
            byte[] ciphertext = cipher.doFinal(plaintext);
            ByteArrayOutputStream out = new ByteArrayOutputStream(header.length + ciphertext.length);
            out.write(header, 0, header.length);
            out.write(ciphertext, 0, ciphertext.length);
            return out.toByteArray();
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    public static byte[] decrypt(byte[] data, char[] passphrase) throws GeneralSecurityException {
        if (data == null) throw new GeneralSecurityException("missing payload");
        if (passphrase == null || passphrase.length == 0) {
            throw new GeneralSecurityException("empty passphrase");
        }
        if (data.length < HEADER_LEN + PAYLOAD_TAG_BYTES) {
            throw new GeneralSecurityException("truncated payload");
        }
        for (int i = 0; i < MAGIC_BYTES.length; i++) {
            if (data[i] != MAGIC_BYTES[i]) throw new GeneralSecurityException("bad magic");
        }
        int version = data[8] & 0xFF;
        if (version != VERSION) throw new GeneralSecurityException("unsupported version");
        ByteBuffer headerBuffer = ByteBuffer.wrap(data, 9, 4);
        int iterations = headerBuffer.getInt();
        if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
            throw new GeneralSecurityException("invalid iterations");
        }
        byte[] salt = Arrays.copyOfRange(data, 13, 13 + SALT_LEN);
        byte[] iv = Arrays.copyOfRange(data, 13 + SALT_LEN, HEADER_LEN);
        byte[] header = Arrays.copyOf(data, HEADER_LEN);
        byte[] key = deriveKey(passphrase, salt, iterations);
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

    private static byte[] header(int version, int iterations, byte[] salt, byte[] iv) {
        ByteBuffer header = ByteBuffer.allocate(HEADER_LEN);
        header.put(MAGIC_BYTES);
        header.put((byte) version);
        header.putInt(iterations);
        header.put(salt);
        header.put(iv);
        return header.array();
    }

    private static byte[] deriveKey(char[] passphrase, byte[] salt, int iterations)
            throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(passphrase, salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
