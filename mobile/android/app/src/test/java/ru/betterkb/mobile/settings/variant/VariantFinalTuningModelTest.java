package ru.betterkb.mobile.settings.variant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VariantFinalTuningModelTest {
    @Test
    public void snapAndDiffHelpersArePure() {
        assertEquals(0.457, VariantFinalTuningModel.snapToStep(0.4567, 0.20, 0.70, 0.001), 1e-9);
        assertEquals(0.20, VariantFinalTuningModel.snapToStep(0.10, 0.20, 0.70, 0.001), 1e-9);
        assertEquals(0.70, VariantFinalTuningModel.snapToStep(0.99, 0.20, 0.70, 0.001), 1e-9);
        assertEquals(5.0, VariantFinalTuningModel.snapToStep(5.4, 3.0, 6.0, 1.0), 1e-9);
        assertFalse(VariantFinalTuningModel.differs(0.4201, 0.42, 0.001));
        assertTrue(VariantFinalTuningModel.differs(0.421, 0.42, 0.001));
        assertFalse(VariantFinalTuningModel.differs(4.0, 4.0, 1.0));
        assertTrue(VariantFinalTuningModel.differs(5.0, 4.0, 1.0));
    }
}
