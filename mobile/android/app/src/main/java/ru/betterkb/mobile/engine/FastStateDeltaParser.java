package ru.betterkb.mobile.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * Allocation-light parser for the flat fast-state delta emitted by
 * bkb_fast_delta. Unexpected payload shapes return false so the caller can
 * fall back to org.json and preserve its behavior.
 */
final class FastStateDeltaParser {
    boolean hasText;
    String text;

    int prefix = -1;
    int oldLen = -1;
    String suffix;

    boolean hasLang;
    String lang;
    boolean hasMode;
    String mode;
    boolean hasShift;
    String shift;

    boolean hasSelStart;
    int selStart;
    boolean hasSelEnd;
    int selEnd;

    boolean hasAllowSwipe;
    boolean allowSwipe;
    boolean hasPhonetic;
    boolean phonetic;

    boolean hasPerf;
    String perf;

    final List<String> candidates = new ArrayList<>();
    boolean hasCandidatesExpanded;
    boolean candidatesExpanded;

    boolean hasContextFix;
    String contextFixOld = "";
    String contextFixNew = "";
    int contextFixStart;
    int contextFixEnd;

    private String src;
    private int pos;
    private int len;
    private int keyStart;
    private int keyEnd;
    private int intValue;

    boolean parse(String json) {
        reset();
        if (json == null || json.isEmpty()) return false;
        src = json;
        pos = 0;
        len = json.length();
        try {
            skipWhitespace();
            if (!consume('{')) return false;
            skipWhitespace();
            if (!consume('}')) {
                while (true) {
                    skipWhitespace();
                    if (!parseKey()) return false;
                    skipWhitespace();
                    if (!consume(':')) return false;
                    skipWhitespace();
                    if (!parseField()) return false;
                    skipWhitespace();
                    char c = nextChar();
                    if (c == '}') break;
                    if (c != ',') return false;
                }
            }
            skipWhitespace();
            return pos == len;
        } catch (RuntimeException ex) {
            return false;
        } finally {
            src = null;
        }
    }

    private void reset() {
        hasText = false;
        text = null;
        prefix = -1;
        oldLen = -1;
        suffix = null;
        hasLang = false;
        lang = null;
        hasMode = false;
        mode = null;
        hasShift = false;
        shift = null;
        hasSelStart = false;
        selStart = 0;
        hasSelEnd = false;
        selEnd = 0;
        hasAllowSwipe = false;
        allowSwipe = false;
        hasPhonetic = false;
        phonetic = false;
        hasPerf = false;
        perf = null;
        candidates.clear();
        hasCandidatesExpanded = false;
        candidatesExpanded = false;
        hasContextFix = false;
        contextFixOld = "";
        contextFixNew = "";
        contextFixStart = 0;
        contextFixEnd = 0;
    }

    private boolean parseField() {
        if (keyIs("text")) {
            String v = parseString();
            if (v == null) return false;
            text = v;
            hasText = true;
            return true;
        }
        if (keyIs("p")) {
            if (!parseInt()) return false;
            prefix = intValue;
            return true;
        }
        if (keyIs("old_len")) {
            if (!parseInt()) return false;
            oldLen = intValue;
            return true;
        }
        if (keyIs("s")) {
            String v = parseString();
            if (v == null) return false;
            suffix = v;
            return true;
        }
        if (keyIs("lang")) {
            String v = parseString();
            if (v == null) return false;
            lang = v;
            hasLang = true;
            return true;
        }
        if (keyIs("mode")) {
            String v = parseString();
            if (v == null) return false;
            mode = v;
            hasMode = true;
            return true;
        }
        if (keyIs("shift")) {
            String v = parseString();
            if (v == null) return false;
            shift = v;
            hasShift = true;
            return true;
        }
        if (keyIs("sel_start")) {
            if (!parseInt()) return false;
            selStart = intValue;
            hasSelStart = true;
            return true;
        }
        if (keyIs("sel_end")) {
            if (!parseInt()) return false;
            selEnd = intValue;
            hasSelEnd = true;
            return true;
        }
        if (keyIs("allow_swipe")) {
            if (!parseBoolean()) return false;
            allowSwipe = intValue != 0;
            hasAllowSwipe = true;
            return true;
        }
        if (keyIs("phonetic")) {
            if (!parseBoolean()) return false;
            phonetic = intValue != 0;
            hasPhonetic = true;
            return true;
        }
        if (keyIs("perf")) {
            String v = parseString();
            if (v == null) return false;
            perf = v;
            hasPerf = true;
            return true;
        }
        if (keyIs("candidates")) return parseCandidates();
        if (keyIs("candidates_expanded")) {
            if (!parseBoolean()) return false;
            candidatesExpanded = intValue != 0;
            hasCandidatesExpanded = true;
            return true;
        }
        if (keyIs("context_fix")) return parseContextFix();
        return skipValue();
    }

    private boolean parseCandidates() {
        if (!consume('[')) return false;
        skipWhitespace();
        if (consume(']')) return true;
        while (true) {
            String value = parseString();
            if (value == null) return false;
            candidates.add(value);
            skipWhitespace();
            char c = nextChar();
            if (c == ']') return true;
            if (c != ',') return false;
            skipWhitespace();
        }
    }

    private boolean parseContextFix() {
        if (matchLiteral("null")) return true;
        if (!consume('{')) return false;
        hasContextFix = true;
        skipWhitespace();
        if (consume('}')) return true;
        while (true) {
            skipWhitespace();
            if (!parseKey()) return false;
            skipWhitespace();
            if (!consume(':')) return false;
            skipWhitespace();
            if (keyIs("old")) {
                String v = parseString();
                if (v == null) return false;
                contextFixOld = v;
            } else if (keyIs("new")) {
                String v = parseString();
                if (v == null) return false;
                contextFixNew = v;
            } else if (keyIs("start")) {
                if (!parseInt()) return false;
                contextFixStart = intValue;
            } else if (keyIs("end")) {
                if (!parseInt()) return false;
                contextFixEnd = intValue;
            } else if (!skipValue()) {
                return false;
            }
            skipWhitespace();
            char c = nextChar();
            if (c == '}') return true;
            if (c != ',') return false;
        }
    }

    private boolean parseKey() {
        if (!consume('"')) return false;
        keyStart = pos;
        while (pos < len) {
            char c = src.charAt(pos);
            if (c == '"') {
                keyEnd = pos;
                pos++;
                return keyEnd > keyStart;
            }
            if (c == '\\' || c < 0x20) return false;
            pos++;
        }
        return false;
    }

    private boolean keyIs(String key) {
        int n = key.length();
        return keyEnd - keyStart == n && src.regionMatches(keyStart, key, 0, n);
    }

    private String parseString() {
        if (pos >= len || src.charAt(pos) != '"') return null;
        pos++;
        int start = pos;
        int p = pos;
        while (p < len) {
            char c = src.charAt(p);
            if (c == '"') {
                pos = p + 1;
                return p == start ? "" : src.substring(start, p);
            }
            if (c == '\\') {
                return parseEscapedString(start, p);
            }
            if (c < 0x20) return null;
            p++;
        }
        return null;
    }

    private String parseEscapedString(int start, int escapePos) {
        StringBuilder sb = new StringBuilder(escapePos - start + 16);
        sb.append(src, start, escapePos);
        pos = escapePos;
        while (pos < len) {
            char c = src.charAt(pos++);
            if (c == '"') return sb.toString();
            if (c < 0x20) return null;
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (pos >= len) return null;
            char e = src.charAt(pos++);
            switch (e) {
                case '"': sb.append('"'); break;
                case '\\': sb.append('\\'); break;
                case '/': sb.append('/'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 't': sb.append('\t'); break;
                case 'u': {
                    if (pos + 4 > len) return null;
                    int value = 0;
                    for (int i = 0; i < 4; i++) {
                        int d = Character.digit(src.charAt(pos++), 16);
                        if (d < 0) return null;
                        value = (value << 4) | d;
                    }
                    sb.append((char) value);
                    break;
                }
                default:
                    return null;
            }
        }
        return null;
    }

    private boolean parseInt() {
        int p = pos;
        int sign = 1;
        if (p < len && src.charAt(p) == '-') {
            sign = -1;
            p++;
        }
        if (p >= len) return false;
        char c = src.charAt(p);
        if (c < '0' || c > '9') return false;
        long value = 0L;
        while (p < len) {
            c = src.charAt(p);
            if (c < '0' || c > '9') break;
            value = value * 10L + (c - '0');
            if (value > 2147483648L) return false;
            p++;
        }
        if (p < len) {
            c = src.charAt(p);
            if (c == '.' || c == 'e' || c == 'E') return false;
        }
        long signed = sign * value;
        if (signed < Integer.MIN_VALUE || signed > Integer.MAX_VALUE) return false;
        intValue = (int) signed;
        pos = p;
        return true;
    }

    private boolean parseBoolean() {
        if (matchLiteral("true")) {
            intValue = 1;
            return true;
        }
        if (matchLiteral("false")) {
            intValue = 0;
            return true;
        }
        return false;
    }

    private boolean skipValue() {
        skipWhitespace();
        if (pos >= len) return false;
        char c = src.charAt(pos);
        switch (c) {
            case '"':
                return skipString();
            case '{': {
                pos++;
                skipWhitespace();
                if (consume('}')) return true;
                while (true) {
                    skipWhitespace();
                    if (!skipString()) return false;
                    skipWhitespace();
                    if (!consume(':')) return false;
                    if (!skipValue()) return false;
                    skipWhitespace();
                    char sep = nextChar();
                    if (sep == '}') return true;
                    if (sep != ',') return false;
                }
            }
            case '[': {
                pos++;
                skipWhitespace();
                if (consume(']')) return true;
                while (true) {
                    if (!skipValue()) return false;
                    skipWhitespace();
                    char sep = nextChar();
                    if (sep == ']') return true;
                    if (sep != ',') return false;
                }
            }
            case 't':
                return matchLiteral("true");
            case 'f':
                return matchLiteral("false");
            case 'n':
                return matchLiteral("null");
            default:
                return skipNumber();
        }
    }

    private boolean skipString() {
        if (!consume('"')) return false;
        while (pos < len) {
            char c = src.charAt(pos++);
            if (c == '"') return true;
            if (c < 0x20) return false;
            if (c == '\\') {
                if (pos >= len) return false;
                char e = src.charAt(pos++);
                if (e == 'u') {
                    if (pos + 4 > len) return false;
                    for (int i = 0; i < 4; i++) {
                        if (Character.digit(src.charAt(pos++), 16) < 0) return false;
                    }
                } else if (e != '"' && e != '\\' && e != '/' && e != 'b'
                        && e != 'f' && e != 'n' && e != 'r' && e != 't') {
                    return false;
                }
            }
        }
        return false;
    }

    private boolean skipNumber() {
        int p = pos;
        if (p < len && src.charAt(p) == '-') p++;
        if (p >= len || src.charAt(p) < '0' || src.charAt(p) > '9') return false;
        while (p < len && src.charAt(p) >= '0' && src.charAt(p) <= '9') p++;
        if (p < len && src.charAt(p) == '.') {
            p++;
            if (p >= len || src.charAt(p) < '0' || src.charAt(p) > '9') return false;
            while (p < len && src.charAt(p) >= '0' && src.charAt(p) <= '9') p++;
        }
        if (p < len && (src.charAt(p) == 'e' || src.charAt(p) == 'E')) {
            p++;
            if (p < len && (src.charAt(p) == '+' || src.charAt(p) == '-')) p++;
            if (p >= len || src.charAt(p) < '0' || src.charAt(p) > '9') return false;
            while (p < len && src.charAt(p) >= '0' && src.charAt(p) <= '9') p++;
        }
        pos = p;
        return true;
    }

    private boolean matchLiteral(String literal) {
        int n = literal.length();
        if (pos + n > len) return false;
        if (!src.regionMatches(pos, literal, 0, n)) return false;
        pos += n;
        return true;
    }

    private void skipWhitespace() {
        while (pos < len) {
            char c = src.charAt(pos);
            if (c != ' ' && c != '\n' && c != '\r' && c != '\t') return;
            pos++;
        }
    }

    private boolean consume(char expected) {
        if (pos < len && src.charAt(pos) == expected) {
            pos++;
            return true;
        }
        return false;
    }

    private char nextChar() {
        if (pos >= len) throw new IllegalStateException("unexpected end");
        return src.charAt(pos++);
    }
}
