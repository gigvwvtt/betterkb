package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class VariantCTuningHelpersTest {
    @Test
    public void exampleCorrectsAtDefaultsWhenAutocorrectOn() {
        VariantCTuningDemo.Result r = VariantCTuningDemo.evaluate(
                true, 0.30, 0.30, 0.55, 0.55, 0.015, 0.015);
        assertTrue(r.corrected);
        assertEquals(VariantCTuningDemo.REASON_FIXED, r.reason);
        assertFalse(r.confidenceAboveDefault);
        assertFalse(r.evidenceAboveDefault);
        assertFalse(r.marginAboveDefault);
    }

    @Test
    public void exampleStaysWhenAutocorrectOff() {
        VariantCTuningDemo.Result r = VariantCTuningDemo.evaluate(
                false, 0.30, 0.30, 0.55, 0.55, 0.015, 0.015);
        assertFalse(r.corrected);
        assertEquals(VariantCTuningDemo.REASON_AUTOCORRECT_OFF, r.reason);
    }

    @Test
    public void exampleReportsFirstThresholdAboveDefault() {
        VariantCTuningDemo.Result conf = VariantCTuningDemo.evaluate(
                true, 0.35, 0.30, 0.55, 0.55, 0.015, 0.015);
        assertFalse(conf.corrected);
        assertEquals(VariantCTuningDemo.REASON_CONFIDENCE_ABOVE_DEFAULT, conf.reason);
        assertTrue(conf.confidenceAboveDefault);

        VariantCTuningDemo.Result evidence = VariantCTuningDemo.evaluate(
                true, 0.30, 0.30, 0.60, 0.55, 0.015, 0.015);
        assertFalse(evidence.corrected);
        assertEquals(VariantCTuningDemo.REASON_EVIDENCE_ABOVE_DEFAULT, evidence.reason);

        VariantCTuningDemo.Result margin = VariantCTuningDemo.evaluate(
                true, 0.30, 0.30, 0.55, 0.55, 0.040, 0.015);
        assertFalse(margin.corrected);
        assertEquals(VariantCTuningDemo.REASON_MARGIN_ABOVE_DEFAULT, margin.reason);

        VariantCTuningDemo.Result relaxed = VariantCTuningDemo.evaluate(
                true, 0.25, 0.30, 0.50, 0.55, 0.0, 0.015);
        assertTrue(relaxed.corrected);
    }

    @Test
    public void searchFilterIsCaseInsensitiveAndMatchesKeywords() {
        List<VariantCSearchIndex.Entry> all = Arrays.asList(
                new VariantCSearchIndex.Entry("Облик", "Тема и размер", "theme palette",
                        "APPEARANCE", "theme", false),
                new VariantCSearchIndex.Entry("Звук и отклик", "Тики", "sound vibrate",
                        "SOUND", "", false),
                new VariantCSearchIndex.Entry("Ёмкость", "Проверка ё", "yo",
                        "HELP", "", false));
        assertEquals(0, VariantCSearchIndex.filter(all, "   ").size());
        assertEquals(0, VariantCSearchIndex.filter(all, null).size());
        assertEquals(1, VariantCSearchIndex.filter(all, "ТЕМА").size());
        assertEquals(1, VariantCSearchIndex.filter(all, "palette").size());
        assertEquals(1, VariantCSearchIndex.filter(all, "емкость").size());
        List<VariantCSearchIndex.Entry> copy = new ArrayList<>(all);
        assertEquals(1, VariantCSearchIndex.filter(copy, "sound").size());
        assertEquals(3, copy.size());
    }
}
