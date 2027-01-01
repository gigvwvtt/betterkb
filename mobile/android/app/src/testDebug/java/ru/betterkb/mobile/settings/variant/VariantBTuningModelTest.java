package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VariantBTuningModelTest {
    @Test
    public void defaultCalibrationFixesIllustrativeWord() {
        VariantBTuningModel.Example ex = VariantBTuningModel.evaluate(
                true, false, true, true, true, true, true,
                0.42, 0.60, 0.01);
        assertEquals(VariantBTuningModel.Status.FIXED, ex.status);
        assertTrue(ex.corrected());
        assertEquals(VariantBTuningModel.WORD_AFTER, ex.afterWord);
        assertEquals("привет привет дела", ex.fixedText);
        assertEquals(3, ex.evidenceCount);
        assertTrue(ex.nextSuggestions);
        assertTrue(ex.emojiSuggestions);
        assertTrue(ex.swipeActive);
    }

    @Test
    public void disabledAutocorrectKeepsWordUntouched() {
        VariantBTuningModel.Example ex = VariantBTuningModel.evaluate(
                false, true, true, false, true, false, false,
                0.42, 0.60, 0.01);
        assertEquals(VariantBTuningModel.Status.OFF, ex.status);
        assertFalse(ex.corrected());
        assertEquals(VariantBTuningModel.WORD_BEFORE, ex.afterWord);
        assertEquals(0, ex.evidenceCount);
        assertFalse(ex.nextSuggestions);
        assertFalse(ex.emojiSuggestions);
        assertFalse(ex.swipeActive);
    }

    @Test
    public void strictThresholdKeepsWordUntouched() {
        VariantBTuningModel.Example ex = VariantBTuningModel.evaluate(
                true, false, true, true, true, true, true,
                0.55, 0.80, 0.01);
        assertEquals(VariantBTuningModel.Status.LEFT_STRICT, ex.status);
        assertFalse(ex.corrected());
        assertEquals(0, ex.evidenceCount);
    }

    @Test
    public void punctuationIsIllustratedOnlyWhenBothTogglesAllowIt() {
        VariantBTuningModel.Example withPunct = VariantBTuningModel.evaluate(
                true, true, true, true, true, false, true,
                0.42, 0.60, 0.01);
        assertEquals(VariantBTuningModel.Status.FIXED_PUNCT, withPunct.status);
        assertTrue(withPunct.fixedText.contains(","));
        assertTrue(withPunct.fixedText.endsWith("."));

        VariantBTuningModel.Example withoutSmartSpace = VariantBTuningModel.evaluate(
                true, true, false, true, true, false, true,
                0.42, 0.60, 0.01);
        assertEquals(VariantBTuningModel.Status.FIXED, withoutSmartSpace.status);
        assertEquals("привет привет дела", withoutSmartSpace.fixedText);
    }

    @Test
    public void evidenceAndContextFollowRealThresholds() {
        VariantBTuningModel.Example ex = VariantBTuningModel.evaluate(
                true, false, true, true, false, false, true,
                0.46, 0.70, 0.01);
        assertTrue(ex.evidenceDictionary);
        assertFalse(ex.evidenceFrequency);
        assertFalse(ex.evidenceContext);
        assertEquals(1, ex.evidenceCount);
    }

    @Test
    public void snapToStepClampsAndRounds() {
        assertEquals(0.457, VariantBTuningModel.snapToStep(0.4567, 0.20, 0.70, 0.001), 1e-9);
        assertEquals(0.20, VariantBTuningModel.snapToStep(0.10, 0.20, 0.70, 0.001), 1e-9);
        assertEquals(0.70, VariantBTuningModel.snapToStep(0.99, 0.20, 0.70, 0.001), 1e-9);
        assertEquals(5.0, VariantBTuningModel.snapToStep(5.4, 3.0, 6.0, 1.0), 1e-9);
        assertEquals(6.0, VariantBTuningModel.snapToStep(8.0, 3.0, 6.0, 1.0), 1e-9);
    }

    @Test
    public void differsUsesStepTolerance() {
        assertFalse(VariantBTuningModel.differs(0.4201, 0.42, 0.001));
        assertTrue(VariantBTuningModel.differs(0.421, 0.42, 0.001));
        assertFalse(VariantBTuningModel.differs(4.0, 4.0, 1.0));
        assertTrue(VariantBTuningModel.differs(5.0, 4.0, 1.0));
    }
}
