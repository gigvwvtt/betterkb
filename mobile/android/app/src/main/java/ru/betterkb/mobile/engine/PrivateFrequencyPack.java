package ru.betterkb.mobile.engine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Validation and naming for a user-provided local frequency dictionary.
 *
 * <p>The accepted input is a plain UTF-8 frequency list in the same format the
 * engine's text loader reads: one {@code word count} or
 * {@code word<TAB>weight} entry per line, optional {@code #} comments and
 * blank lines. Validation is strict so a wrong-language or malformed file is
 * rejected before it can replace the active dictionary; the engine itself
 * silently skips lines it cannot parse.
 */
public final class PrivateFrequencyPack {
    public static final long MAX_BYTES = 8L * 1024L * 1024L;
    public static final int MAX_WORD_CHARS = 32;
    public static final String RU_FILE = "ru_frequency.user.txt";
    public static final String EN_FILE = "en_frequency.user.txt";
    public static final String RU_META = "ru_frequency.user.meta";
    public static final String EN_META = "en_frequency.user.meta";
    public static final String RU_COMPANION = "ru_frequency.user.bkdict";
    public static final String EN_COMPANION = "en_frequency.user.bkdict";

    public enum Status {
        OK("ok"),
        EMPTY("empty"),
        TOO_LARGE("too_large"),
        NOT_TEXT("not_text"),
        UNSUPPORTED_ZIP("unsupported_zip"),
        UNSUPPORTED_BINARY("unsupported_binary"),
        INVALID_FORMAT("invalid_format"),
        WRONG_LANGUAGE("wrong_language"),
        NO_WORDS("no_words"),
        READ_ERROR("read_error");

        public final String code;

        Status(String code) {
            this.code = code;
        }
    }

    public static final class Result {
        public final Status status;
        public final int words;
        public final long bytes;
        public final int line;
        public final String detail;

        Result(Status status, int words, long bytes, int line, String detail) {
            this.status = status;
            this.words = words;
            this.bytes = bytes;
            this.line = line;
            this.detail = detail == null ? "" : detail;
        }

        public boolean ok() {
            return status == Status.OK;
        }

        static Result fail(Status status, long bytes, int line, String detail) {
            return new Result(status, 0, bytes, line, detail);
        }
    }

    public static final class ReadResult {
        public final Result result;
        public final byte[] data;

        public ReadResult(Result result, byte[] data) {
            this.result = result;
            this.data = data;
        }
    }

    private PrivateFrequencyPack() {
    }

    public static String normalizeLanguage(String language) {
        String value = language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
        return value.startsWith("en") ? "en" : "ru";
    }

    public static String displayCode(String language) {
        return "en".equals(normalizeLanguage(language)) ? "EN" : "RU";
    }

    public static String fileName(String language) {
        return "en".equals(normalizeLanguage(language)) ? EN_FILE : RU_FILE;
    }

    public static String metaName(String language) {
        return "en".equals(normalizeLanguage(language)) ? EN_META : RU_META;
    }

    public static String companionName(String language) {
        return "en".equals(normalizeLanguage(language)) ? EN_COMPANION : RU_COMPANION;
    }

    public static ReadResult readError(String detail) {
        return new ReadResult(Result.fail(Status.READ_ERROR, 0, 0, detail), null);
    }

    /** Reads at most {@link #MAX_BYTES} and validates the bytes; never trusts the stream size. */
    public static ReadResult read(InputStream input, String language) {
        if (input == null) return readError("null_stream");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0L;
        try {
            while (true) {
                int n = input.read(buffer);
                if (n < 0) break;
                if (n == 0) continue;
                total += n;
                if (total > MAX_BYTES) {
                    return new ReadResult(Result.fail(Status.TOO_LARGE, total, 0, ""), null);
                }
                out.write(buffer, 0, n);
            }
        } catch (IOException | RuntimeException ex) {
            return readError(ex.getClass().getSimpleName());
        }
        byte[] data = out.toByteArray();
        Result result = validate(data, language);
        return new ReadResult(result, result.ok() ? data : null);
    }

    public static Result validate(byte[] data, String language) {
        if (data == null || data.length == 0) {
            return Result.fail(Status.EMPTY, 0, 0, "");
        }
        long length = data.length;
        if (length > MAX_BYTES) {
            return Result.fail(Status.TOO_LARGE, length, 0, "");
        }
        if (startsWith(data, (byte) 'P', (byte) 'K', (byte) 3, (byte) 4)
                || startsWith(data, (byte) 'P', (byte) 'K', (byte) 5, (byte) 6)
                || startsWith(data, (byte) 'P', (byte) 'K', (byte) 7, (byte) 8)) {
            return Result.fail(Status.UNSUPPORTED_ZIP, length, 0, "");
        }
        if (startsWith(data, (byte) 'B', (byte) 'K', (byte) 'D', (byte) '1')
                || startsWith(data, (byte) 'B', (byte) 'K', (byte) 'D', (byte) '2')) {
            return Result.fail(Status.UNSUPPORTED_BINARY, length, 0, "");
        }

        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data))
                    .toString();
        } catch (CharacterCodingException ex) {
            return Result.fail(Status.NOT_TEXT, length, 0, "bad_utf8");
        }
        if (text.indexOf('\u0000') >= 0) {
            return Result.fail(Status.NOT_TEXT, length, 0, "nul_byte");
        }
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }

        String lang = normalizeLanguage(language);
        boolean english = "en".equals(lang);
        int words = 0;
        int lineNumber = 0;
        int start = 0;
        int n = text.length();
        while (start <= n) {
            int end = text.indexOf('\n', start);
            if (end < 0) end = n;
            lineNumber++;
            String rawLine = text.substring(start, end);
            if (rawLine.endsWith("\r")) rawLine = rawLine.substring(0, rawLine.length() - 1);
            String line = rawLine.trim();
            if (!line.isEmpty() && !line.startsWith("#")) {
                int sep = separatorIndex(line);
                if (sep <= 0) {
                    return Result.fail(Status.INVALID_FORMAT, length, lineNumber, "missing_count");
                }
                String word = line.substring(0, sep);
                String count = line.substring(sep + 1).trim();
                if (!validCount(count)) {
                    return Result.fail(Status.INVALID_FORMAT, length, lineNumber, "bad_count");
                }
                Status wordStatus = validateWord(word, english);
                if (wordStatus != Status.OK) {
                    String detail = wordStatus == Status.WRONG_LANGUAGE
                            ? "other_language" : "bad_word";
                    return Result.fail(wordStatus, length, lineNumber, detail);
                }
                words++;
            }
            if (end == n) break;
            start = end + 1;
        }
        if (words == 0) {
            return Result.fail(Status.NO_WORDS, length, 0, "");
        }
        return new Result(Status.OK, words, length, 0, "");
    }

    private static int separatorIndex(String line) {
        int space = line.indexOf(' ');
        int tab = line.indexOf('\t');
        if (space < 0) return tab;
        if (tab < 0) return space;
        return Math.min(space, tab);
    }

    private static boolean validCount(String value) {
        if (value.isEmpty() || value.length() > 20) return false;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch < '0' || ch > '9') return false;
        }
        try {
            Long.parseUnsignedLong(value);
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private static Status validateWord(String word, boolean english) {
        if (word.isEmpty() || word.length() > MAX_WORD_CHARS) return Status.INVALID_FORMAT;
        int letters = 0;
        boolean otherLanguage = false;
        boolean invalid = false;
        boolean prevHyphen = false;
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            if (ch == '-') {
                if (english || i == 0 || i == word.length() - 1 || prevHyphen) {
                    invalid = true;
                }
                prevHyphen = true;
                continue;
            }
            prevHyphen = false;
            if (english) {
                if (isAsciiLetter(ch)) {
                    letters++;
                    continue;
                }
                if (isRussianLetter(ch)) otherLanguage = true;
                invalid = true;
            } else {
                if (isRussianLetter(ch)) {
                    letters++;
                    continue;
                }
                if (isAsciiLetter(ch)) otherLanguage = true;
                invalid = true;
            }
        }
        if (otherLanguage && letters == 0) return Status.WRONG_LANGUAGE;
        if (invalid || letters == 0) return Status.INVALID_FORMAT;
        return Status.OK;
    }

    private static boolean isAsciiLetter(char ch) {
        return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z');
    }

    private static boolean isRussianLetter(char ch) {
        return (ch >= '\u0410' && ch <= '\u044F') || ch == '\u0401' || ch == '\u0451';
    }

    private static boolean startsWith(byte[] data, byte... magic) {
        if (data.length < magic.length) return false;
        for (int i = 0; i < magic.length; i++) {
            if (data[i] != magic[i]) return false;
        }
        return true;
    }

    public static String sha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data == null ? new byte[0] : data);
            StringBuilder out = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                out.append(String.format(Locale.ROOT, "%02x", b & 0xFF));
            }
            return out.toString();
        } catch (NoSuchAlgorithmException ex) {
            return "";
        }
    }
}
