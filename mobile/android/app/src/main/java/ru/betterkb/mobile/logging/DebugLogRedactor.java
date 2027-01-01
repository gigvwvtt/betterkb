package ru.betterkb.mobile.logging;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Pure-Java redaction for exported debug logs. Replaces user-typed text and
 * candidate words with per-export non-reversible tokens while keeping event,
 * gate, count, flag and timing fields intact. The token key is random per
 * export, so equal words still correlate inside one export and cannot be
 * matched across exports or against a dictionary.
 */
public final class DebugLogRedactor {
    private static final String TOKEN_PREFIX = "u";
    private static final int HMAC_HEX_CHARS = 10;
    private static final int KEY_BYTES = 32;
    private static final String MAC_ALGORITHM = "HmacSHA256";
    private static final Set<String> CONTROL_LABELS = new HashSet<>(Arrays.asList(
            "space", "⌫", "⏎", "⇧", "123", "symbols", "ABC", "shift", "ctrl", "alt",
            "base", "enter", "tab", "delete", "backspace", "caps", "emoji", "letters",
            "punct"));
    private static final String CANDIDATE_POPOVER = "candidate popover ";
    private static final String CANDIDATES_BG = "candidates bg=";
    private static final String HOLD_PICK = "hold pick ";
    private static final String TAP_DROP = "tapDrop ";

    private final byte[] key;

    public DebugLogRedactor() {
        this(randomKey());
    }

    DebugLogRedactor(byte[] key) {
        if (key == null || key.length == 0) throw new IllegalArgumentException("key");
        this.key = Arrays.copyOf(key, key.length);
    }

    public String redact(String text) {
        if (text == null || text.isEmpty()) return "";
        StringBuilder out = new StringBuilder(text.length());
        int start = 0;
        int n = text.length();
        while (start < n) {
            int end = text.indexOf('\n', start);
            boolean hasNewline = end >= 0;
            int lineEnd = hasNewline ? end : n;
            String line = text.substring(start, lineEnd);
            if (line.endsWith("\r")) {
                out.append(redactLine(line.substring(0, line.length() - 1))).append('\r');
            } else {
                out.append(redactLine(line));
            }
            if (hasNewline) out.append('\n');
            start = lineEnd + 1;
        }
        return out.toString();
    }

    public String redactLine(String line) {
        if (line == null || line.isEmpty()) return "";
        boolean core = line.contains("lvl=") && line.contains(" src=") && line.contains(" ev=");
        boolean autocorrectContext = line.contains("ev=commit") || line.contains("src=autocorrect");
        boolean holdPick = line.contains(HOLD_PICK);
        String out = redactKeyValues(line, core, autocorrectContext, holdPick);
        if (!core) {
            out = redactCandidatePopover(out);
            out = redactCandidatesBracket(out);
            if (out.contains(TAP_DROP)) out = redactTapDrop(out);
        }
        return out;
    }

    private String redactKeyValues(String line, boolean core, boolean autocorrectContext, boolean holdPick) {
        StringBuilder out = new StringBuilder(line.length());
        int i = 0;
        int n = line.length();
        while (i < n) {
            char c = line.charAt(i);
            boolean boundary = i == 0 || Character.isWhitespace(line.charAt(i - 1));
            if (boundary && isKeyStart(c)) {
                int k = i + 1;
                while (k < n && isKeyChar(line.charAt(k))) k++;
                if (k < n && line.charAt(k) == '=') {
                    String key = line.substring(i, k);
                    int valStart = k + 1;
                    if (valStart < n) {
                        boolean quoted = line.charAt(valStart) == '"';
                        int valEnd;
                        String decoded;
                        if (quoted) {
                            int j = valStart + 1;
                            StringBuilder raw = new StringBuilder();
                            boolean closed = false;
                            while (j < n) {
                                char q = line.charAt(j);
                                if (q == '\\' && j + 1 < n) {
                                    char esc = line.charAt(j + 1);
                                    if (esc == 'n') raw.append('\n');
                                    else if (esc == 'r') raw.append('\r');
                                    else if (esc == 't') raw.append('\t');
                                    else raw.append(esc);
                                    j += 2;
                                } else if (q == '"') {
                                    j++;
                                    closed = true;
                                    break;
                                } else {
                                    raw.append(q);
                                    j++;
                                }
                            }
                            if (!closed) {
                                out.append(line, i, n);
                                break;
                            }
                            valEnd = j;
                            decoded = raw.toString();
                        } else {
                            int j = valStart;
                            while (j < n && !Character.isWhitespace(line.charAt(j))) j++;
                            valEnd = j;
                            decoded = line.substring(valStart, valEnd);
                        }
                        String replacement = replacementFor(key, decoded, core, autocorrectContext, holdPick);
                        if (replacement != null) {
                            out.append(key).append('=');
                            if (quoted) out.append('"').append(replacement).append('"');
                            else out.append(replacement);
                        } else {
                            out.append(line, i, valEnd);
                        }
                        i = valEnd;
                        continue;
                    }
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private String replacementFor(String key, String value, boolean core,
                                  boolean autocorrectContext, boolean holdPick) {
        if (core) {
            if (key.equals("cands")) return redactList(value);
            if (key.equals("word") || key.equals("typed") || key.equals("cand")
                    || key.equals("first") || key.equals("text")) {
                return redactWord(value);
            }
            if (key.equals("label")) return redactLabel(value);
            if ((key.equals("from") || key.equals("to")) && autocorrectContext) {
                return redactWord(value);
            }
            return null;
        }
        if (key.equals("label") || key.equals("engine.tap") || key.equals("engine.slideTap")
                || key.equals("tap") || key.equals("target") || key.equals("mod")) {
            return redactLabel(value);
        }
        if (key.equals("value") && holdPick) return redactLabel(value);
        return null;
    }

    private String redactWord(String value) {
        if (value == null || value.isEmpty()) return null;
        return token(value);
    }

    private String redactList(String value) {
        if (value == null || value.isEmpty()) return null;
        String[] parts = value.split(",", -1);
        StringBuilder out = new StringBuilder();
        boolean changed = false;
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) out.append(',');
            String part = parts[i];
            if (part.isEmpty()) {
                out.append(part);
            } else {
                out.append(token(part));
                changed = true;
            }
        }
        return changed ? out.toString() : null;
    }

    private String redactLabel(String value) {
        if (value == null || value.isEmpty()) return null;
        if (CONTROL_LABELS.contains(value)) return null;
        if (!containsLetterOrDigit(value)) return null;
        return token(value);
    }

    private String redactCandidatePopover(String line) {
        int idx = line.indexOf(CANDIDATE_POPOVER);
        if (idx < 0) return line;
        int start = idx + CANDIDATE_POPOVER.length();
        if (start >= line.length()) return line;
        String word = line.substring(start);
        if (word.trim().isEmpty()) return line;
        return line.substring(0, start) + token(word);
    }

    private String redactCandidatesBracket(String line) {
        if (!line.contains(CANDIDATES_BG)) return line;
        int open = line.indexOf('[', line.indexOf(CANDIDATES_BG));
        if (open < 0) return line;
        int close = line.indexOf(']', open + 1);
        if (close < 0) return line;
        String inner = line.substring(open + 1, close);
        if (inner.isEmpty()) return line;
        String redacted = redactList(inner.trim());
        if (redacted == null) redacted = inner;
        return line.substring(0, open + 1) + redacted + line.substring(close);
    }

    private String redactTapDrop(String line) {
        StringBuilder out = new StringBuilder(line.length());
        int i = 0;
        int n = line.length();
        while (i < n) {
            char c = line.charAt(i);
            if (c == '(') {
                int close = line.indexOf(')', i + 1);
                if (close > i) {
                    String inner = line.substring(i + 1, close);
                    String replacement = redactLabel(inner);
                    out.append('(').append(replacement == null ? inner : replacement).append(')');
                    i = close + 1;
                    continue;
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private String token(String value) {
        try {
            Mac mac = Mac.getInstance(MAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, MAC_ALGORITHM));
            byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >>> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            int len = value.codePointCount(0, value.length());
            return TOKEN_PREFIX + len + "_" + hex.substring(0, HMAC_HEX_CHARS);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC unavailable", ex);
        }
    }

    private static boolean isKeyStart(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_';
    }

    private static boolean isKeyChar(char c) {
        return isKeyStart(c) || (c >= '0' && c <= '9') || c == '.' || c == '-';
    }

    private static boolean containsLetterOrDigit(String value) {
        for (int i = 0; i < value.length(); ) {
            int cp = value.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) return true;
            i += Character.charCount(cp);
        }
        return false;
    }

    private static byte[] randomKey() {
        byte[] bytes = new byte[KEY_BYTES];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }
}
