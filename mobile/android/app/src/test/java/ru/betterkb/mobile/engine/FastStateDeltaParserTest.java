package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FastStateDeltaParserTest {
    @Test
    public void parsesFastDeltaPayload() {
        FastStateDeltaParser parser = new FastStateDeltaParser();
        String json = "{\"p\":6,\"old_len\":6,\"s\":\"\u0442\",\"lang\":\"ru\","
                + "\"mode\":\"letters\",\"shift\":\"off\",\"candidates\":[\"\u043f\u0440\u0438\u0432\u0435\u0442\",\"\u043f\u0440\u0438\u0432\u0435\u0442\u0441\u0442\u0432\u0438\u0435\"],"
                + "\"sel_start\":7,\"sel_end\":7,\"allow_swipe\":true,\"phonetic\":false,"
                + "\"context_fix\":null,\"perf\":\"\"}";
        assertTrue(parser.parse(json));
        assertEquals(6, parser.prefix);
        assertEquals(6, parser.oldLen);
        assertEquals("\u0442", parser.suffix);
        assertTrue(parser.hasLang);
        assertEquals("ru", parser.lang);
        assertEquals("letters", parser.mode);
        assertEquals("off", parser.shift);
        assertEquals(7, parser.selStart);
        assertEquals(7, parser.selEnd);
        assertTrue(parser.allowSwipe);
        assertFalse(parser.phonetic);
        assertFalse(parser.hasContextFix);
        assertEquals("", parser.perf);
        assertEquals(2, parser.candidates.size());
        assertEquals("\u043f\u0440\u0438\u0432\u0435\u0442", parser.candidates.get(0));
    }

    @Test
    public void parsesTextSnapshotAndEscapes() {
        FastStateDeltaParser parser = new FastStateDeltaParser();
        String json = "{\"text\":\"a\\\"b\\\\c\\n\\u043f\\ud83d\\ude00\","
                + "\"candidates\":[\"x\\ty\"],\"perf\":\"p\\\\q\"}";
        assertTrue(parser.parse(json));
        assertTrue(parser.hasText);
        assertEquals("a\"b\\c\n\u043f\ud83d\ude00", parser.text);
        assertEquals("x\ty", parser.candidates.get(0));
        assertEquals("p\\q", parser.perf);
        assertFalse(parser.hasLang);
        assertFalse(parser.hasSelStart);
        assertEquals(-1, parser.prefix);
    }

    @Test
    public void parsesCandidatesExpandedFlag() {
        FastStateDeltaParser parser = new FastStateDeltaParser();
        assertTrue(parser.parse("{\"p\":0,\"old_len\":0,\"s\":\"\",\"candidates\":[\"a\"],"
                + "\"candidates_expanded\":false}"));
        assertTrue(parser.hasCandidatesExpanded);
        assertFalse(parser.candidatesExpanded);
        assertTrue(parser.parse("{\"candidates\":[\"a\",\"b\"],\"candidates_expanded\":true}"));
        assertTrue(parser.hasCandidatesExpanded);
        assertTrue(parser.candidatesExpanded);
        assertTrue(parser.parse("{\"candidates\":[\"a\"]}"));
        assertFalse(parser.hasCandidatesExpanded);
        assertFalse(parser.candidatesExpanded);
    }

    @Test
    public void parsesContextFixObject() {
        FastStateDeltaParser parser = new FastStateDeltaParser();
        String json = "{\"p\":1,\"old_len\":1,\"s\":\"\",\"context_fix\":"
                + "{\"old\":\"old\",\"new\":\"new\",\"start\":2,\"end\":5}}";
        assertTrue(parser.parse(json));
        assertTrue(parser.hasContextFix);
        assertEquals("old", parser.contextFixOld);
        assertEquals("new", parser.contextFixNew);
        assertEquals(2, parser.contextFixStart);
        assertEquals(5, parser.contextFixEnd);
    }

    @Test
    public void skipsUnknownNestedFields() {
        FastStateDeltaParser parser = new FastStateDeltaParser();
        String json = "{\"extra\":{\"a\":[1,2.5e-3,true,null,\"x\"]},\"s\":\"ok\",\"p\":0,\"old_len\":0}";
        assertTrue(parser.parse(json));
        assertEquals("ok", parser.suffix);
        assertEquals(0, parser.prefix);
        assertEquals(0, parser.oldLen);
    }

    @Test
    public void rejectsUnexpectedShapesForFallback() {
        FastStateDeltaParser parser = new FastStateDeltaParser();
        assertFalse(parser.parse("{\"p\":\"1\",\"old_len\":1,\"s\":\"\"}"));
        assertFalse(parser.parse("{\"candidates\":[1]}"));
        assertFalse(parser.parse("{\"lang\":null}"));
        assertFalse(parser.parse("{\"p\":1.5}"));
        assertFalse(parser.parse("{\"p\":1"));
        assertFalse(parser.parse("not json"));
        assertFalse(parser.parse(""));
    }

    @Test
    public void resetsStateBetweenParses() {
        FastStateDeltaParser parser = new FastStateDeltaParser();
        assertTrue(parser.parse("{\"p\":3,\"old_len\":5,\"s\":\"x\",\"lang\":\"en\","
                + "\"candidates\":[\"a\"],\"context_fix\":{\"old\":\"o\",\"new\":\"n\"}}"));
        assertTrue(parser.parse("{\"text\":\"fresh\"}"));
        assertTrue(parser.hasText);
        assertEquals("fresh", parser.text);
        assertFalse(parser.hasLang);
        assertEquals(-1, parser.prefix);
        assertEquals(-1, parser.oldLen);
        assertTrue(parser.candidates.isEmpty());
        assertFalse(parser.hasContextFix);
        assertEquals("", parser.contextFixOld);
    }
}
