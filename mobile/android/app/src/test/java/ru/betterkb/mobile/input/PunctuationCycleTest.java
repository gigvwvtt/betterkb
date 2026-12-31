package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PunctuationCycleTest {
    @Test
    public void startsAtPeriodAndCyclesForward() {
        PunctuationCycle cycle = new PunctuationCycle();
        assertEquals(".", cycle.current());
        cycle.cycle(1);
        assertEquals(",", cycle.current());
        cycle.cycle(-1);
        assertEquals(".", cycle.current());
    }

    @Test
    public void wrapsBothDirections() {
        PunctuationCycle cycle = new PunctuationCycle();
        cycle.cycle(-1);
        assertEquals(")", cycle.current());
        cycle.cycle(1);
        assertEquals(".", cycle.current());
    }

    @Test
    public void takeResetsToPeriod() {
        PunctuationCycle cycle = new PunctuationCycle();
        cycle.cycle(2);
        assertEquals("?", cycle.takeAndReset());
        assertEquals(".", cycle.current());
    }

    @Test
    public void periodKeyIsRecognized() {
        PunctuationCycle cycle = new PunctuationCycle();
        assertTrue(cycle.isPeriodKey("."));
        assertFalse(cycle.isPeriodKey(","));
    }
}
