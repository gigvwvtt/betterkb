package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SuggestionRefreshGateTest {
    @Test
    public void advanceInvalidatesTasksQueuedBeforeMutation() {
        SuggestionRefreshGate gate = new SuggestionRefreshGate();
        int queued = gate.current();
        assertTrue(gate.isCurrent(queued));
        assertFalse(gate.isStale(queued));

        gate.advance();
        assertTrue(gate.isStale(queued));
        assertFalse(gate.isCurrent(queued));

        int afterMutation = gate.current();
        assertTrue(gate.isCurrent(afterMutation));
        assertFalse(gate.isStale(afterMutation));
    }

    @Test
    public void expansionUsesLatestRefreshGeneration() {
        SuggestionRefreshGate gate = new SuggestionRefreshGate();
        int pendingRefresh = gate.current();
        gate.advance();
        assertFalse(gate.isCurrent(pendingRefresh));

        int expansion = gate.current();
        gate.advance();
        assertTrue(gate.isStale(expansion));
        assertTrue(gate.isCurrent(gate.current()));
    }
}
