package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DebugLogRedactorTest {
    private static final Pattern TOKEN = Pattern.compile("u\\d+_[0-9a-f]{10}");

    private static String firstToken(String line) {
        Matcher m = TOKEN.matcher(line);
        assertTrue("expected token in: " + line, m.find());
        return m.group();
    }

    private static String tokenFor(String line, String key) {
        Matcher m = Pattern.compile(Pattern.quote(key + "=\"") + "(u\\d+_[0-9a-f]{10})\"")
                .matcher(line);
        assertTrue("expected " + key + " token in: " + line, m.find());
        return m.group(1);
    }

    private static boolean hasRaw(String line, String raw) {
        return line.contains(raw);
    }

    @Test
    public void redactsCoreTextFieldsAndKeepsStructure() {
        DebugLogRedactor redactor = new DebugLogRedactor();
        String tap = "lvl=debug src=typing ev=tap label=\"а\" dx=1.5 ok=true word=\"привет\" "
                + "lang=ru mode=letters shift=off text_len=12 count=3 cands=\"привет,приветик\" perf=\"p=1\"";
        String commit = "lvl=debug src=typing ev=commit trigger=space typed=\"привт\" autocorrect=true "
                + "from=\"привт\" to=\"привет\" count=3 cands=\"привет,приветик\" lang=ru";
        String decision = "lvl=debug src=autocorrect ev=decision typed=\"привт\" known=false "
                + "typed_count=1 maxd=2 cand=\"привет\" cand_count=42 cost=1 accepted=true "
                + "gate=\"confidence_gate\" lang=ru blocked=0";
        String rules = "lvl=debug src=row_rules ev=decision rule=\"learned\" selected=0 index=1 "
                + "count=3 lang=ru text=\"секрет\"";
        String swipe = "lvl=debug src=gestures ev=swipe outcome=\"ok\" first=\"привет\" "
                + "count=2 cands=\"привет,приветик\" lang=ru mode=letters";

        String outTap = redactor.redactLine(tap);
        String outCommit = redactor.redactLine(commit);
        String outDecision = redactor.redactLine(decision);
        String outRules = redactor.redactLine(rules);
        String outSwipe = redactor.redactLine(swipe);

        for (String leaked : new String[]{"привет", "привт", "секрет", "приветик"}) {
            assertFalse(hasRaw(outTap, leaked));
            assertFalse(hasRaw(outCommit, leaked));
            assertFalse(hasRaw(outDecision, leaked));
            assertFalse(hasRaw(outRules, leaked));
            assertFalse(hasRaw(outSwipe, leaked));
        }
        assertFalse(hasRaw(outTap, "label=\"а\""));

        assertTrue(outTap.contains("ev=tap"));
        assertTrue(outTap.contains("dx=1.5"));
        assertTrue(outTap.contains("ok=true"));
        assertTrue(outTap.contains("lang=ru"));
        assertTrue(outTap.contains("text_len=12"));
        assertTrue(outTap.contains("count=3"));
        assertTrue(outTap.contains("perf=\"p=1\""));
        assertTrue(outCommit.contains("trigger=space"));
        assertTrue(outDecision.contains("gate=\"confidence_gate\""));
        assertTrue(outDecision.contains("typed_count=1"));
        assertTrue(outDecision.contains("maxd=2"));
        assertTrue(outDecision.contains("cand_count=42"));
        assertTrue(outDecision.contains("cost=1"));
        assertTrue(outDecision.contains("blocked=0"));
        assertTrue(outRules.contains("rule=\"learned\""));
        assertTrue(outRules.contains("count=3"));
        assertTrue(outSwipe.contains("outcome=\"ok\""));

        String labelToken = tokenFor(outTap, "label");
        String wordToken = tokenFor(outTap, "word");
        String typedToken = tokenFor(outCommit, "typed");
        assertNotEquals("label token differs from word token", labelToken, wordToken);
        assertEquals(typedToken, tokenFor(outCommit, "from"));
        assertEquals("same typed word across tap/commit/decision correlates",
                typedToken, tokenFor(outDecision, "typed"));
        assertEquals("candidate correlates with word", wordToken, tokenFor(outDecision, "cand"));
        assertTrue(outTap.contains("cands=\"" + wordToken + ","));
        assertEquals(wordToken, tokenFor(outSwipe, "first"));
    }

    @Test
    public void preservesSafeLabelsAndRedactsLettersAndDigits() {
        DebugLogRedactor redactor = new DebugLogRedactor();
        for (String safe : new String[]{"space", "⌫", "⏎", "⇧", "123", "symbols", "ABC", "!"}) {
            String line = "lvl=debug src=typing ev=tap label=\"" + safe + "\" count=1";
            String out = redactor.redactLine(line);
            assertTrue("control label preserved: " + safe + " -> " + out,
                    out.contains("label=\"" + safe + "\""));
        }
        String letter = redactor.redactLine("lvl=debug src=typing ev=tap label=\"ф\" count=1");
        String digit = redactor.redactLine("lvl=debug src=typing ev=tap label=\"7\" count=1");
        assertFalse(letter.contains("ф"));
        assertFalse(digit.contains("label=\"7\""));
        assertTrue(letter.matches(".*label=\"u1_[0-9a-f]{10}\".*"));
        assertTrue(digit.matches(".*label=\"u1_[0-9a-f]{10}\".*"));
    }

    @Test
    public void keepsNonUserStateTransitionsAndMetricsUntouched() {
        DebugLogRedactor redactor = new DebugLogRedactor();
        String state = "2027-01-01 10:00:00.000 I/betterkb.state: "
                + "ev=language.change from=\"ru\" to=\"en\"";
        assertEquals(state, redactor.redactLine(state));
        String setting = "2027-01-01 10:00:00.000 I/betterkb.state: "
                + "ev=setting.change key=\"theme\" value=\"dark\" from=\"light\" to=\"dark\"";
        assertEquals(setting, redactor.redactLine(setting));
        String metric = "metric name=typing.tap count=12 min=1 max=5 sum=20 avg=1";
        assertEquals(metric, redactor.redactLine(metric));
        String session = "2027-01-01 10:00:00.000 I/betterkb.session: session.start "
                + "version=\"1.0\" model=\"Pixel 8\" api=35 space_label=\"layout\"";
        assertEquals(session, redactor.redactLine(session));
    }

    @Test
    public void redactsPlainPerfLinesAndBracketedCandidates() {
        DebugLogRedactor redactor = new DebugLogRedactor();
        String engineTap = "2027-01-01 10:00:00.000 D/betterkb.perf: engine.tap=ф native=4ms act=1ms";
        String tap = "2027-01-01 10:00:00.000 D/betterkb.perf: tap=я ok=true 4ms cand=3 text=12 lang=ru";
        String popover = "2027-01-01 10:00:00.000 D/betterkb.perf: candidate popover кошка";
        String holdPanel = "2027-01-01 10:00:00.000 D/betterkb.perf: hold panel key=2 label=б options=4 cols=2";
        String holdPick = "2027-01-01 10:00:00.000 D/betterkb.perf: hold pick key=2 value=ё punct=false";
        String holdBase = "2027-01-01 10:00:00.000 D/betterkb.perf: hold pick key=2 value=base punct=false";
        String slide = "2027-01-01 10:00:00.000 D/betterkb.perf: slide mod=shift kind=letter target=ю shift=false ok=true";
        String tapDrop = "2027-01-01 10:00:00.000 D/betterkb.perf: tapDrop start=0(а) end=1(space) dx=1.0 dy=2.0";
        String candidates = "2027-01-01 10:00:00.000 D/betterkb.perf: candidates bg=2ms refresh=3ms "
                + "expanded=false count=2 [кошка,собака]";
        String controlTap = "2027-01-01 10:00:00.000 D/betterkb.perf: engine.tap=space shift=off";

        String outEngineTap = redactor.redactLine(engineTap);
        String outTap = redactor.redactLine(tap);
        String outPopover = redactor.redactLine(popover);
        String outHoldPanel = redactor.redactLine(holdPanel);
        String outHoldPick = redactor.redactLine(holdPick);
        String outHoldBase = redactor.redactLine(holdBase);
        String outSlide = redactor.redactLine(slide);
        String outTapDrop = redactor.redactLine(tapDrop);
        String outCandidates = redactor.redactLine(candidates);
        String outControlTap = redactor.redactLine(controlTap);

        assertFalse(outEngineTap.contains("ф"));
        assertFalse(outTap.contains("я"));
        assertFalse(outPopover.contains("кошка"));
        assertFalse(outHoldPanel.contains("б"));
        assertFalse(outHoldPick.contains("ё"));
        assertFalse(outSlide.contains("ю"));
        assertFalse(outTapDrop.contains("а"));
        assertFalse(outCandidates.contains("кошка"));
        assertFalse(outCandidates.contains("собака"));
        assertTrue(outTap.contains("cand=3"));
        assertTrue(outTap.contains("text=12"));
        assertTrue(outHoldBase.contains("value=base"));
        assertTrue(outSlide.contains("mod=shift"));
        assertTrue(outTapDrop.contains("end=1(space)"));
        assertTrue(outControlTap.contains("engine.tap=space"));
        assertTrue(outPopover.contains("candidate popover u5_"));
        assertTrue(outCandidates.contains("count=2 [u5_"));
        assertTrue("candidate list correlates with popover word",
                outCandidates.contains(firstToken(outPopover)));
    }

    @Test
    public void preservesEmptyValuesEscapesAndNonUserTextLengths() {
        DebugLogRedactor redactor = new DebugLogRedactor();
        String line = "lvl=debug src=candidates ev=refresh gate=\"normal\" typed=\"\" count=0 "
                + "cands=\"\" perf=\"p=1\"";
        String out = redactor.redactLine(line);
        assertTrue(out.contains("typed=\"\""));
        assertTrue(out.contains("cands=\"\""));
        assertTrue(out.contains("gate=\"normal\""));
        assertTrue(out.contains("perf=\"p=1\""));

        String escaped = redactor.redactLine("lvl=debug src=typing ev=commit typed=\"a\\\"b\" from=\"\" to=\"\" lang=ru");
        assertFalse(escaped.contains("a\\\"b"));
        assertTrue(escaped.contains("from=\"\""));
        assertTrue(escaped.contains("to=\"\""));
    }

    @Test
    public void tokensArePerExportAndMultilineRedactionKeepsNewlines() {
        String line = "lvl=debug src=typing ev=tap label=\"а\" word=\"слово\" count=1";
        String first = new DebugLogRedactor().redact(line);
        String second = new DebugLogRedactor().redact(line);
        assertNotEquals(first, second);
        Matcher matcher = TOKEN.matcher(first);
        int tokenCount = 0;
        while (matcher.find()) tokenCount++;
        assertEquals(2, tokenCount);
        String multi = new DebugLogRedactor().redact(line + "\n" + line);
        assertTrue(multi.contains("\n"));
        String[] parts = multi.split("\n");
        assertEquals(2, parts.length);
        assertEquals(parts[0], parts[1]);
        assertEquals("", new DebugLogRedactor().redact(null));
        assertEquals("", new DebugLogRedactor().redactLine(""));
    }
}
