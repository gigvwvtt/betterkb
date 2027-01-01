package ru.betterkb.mobile.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CandidateRefreshPolicyTest {
    @Test
    public void commitLabelsUseImmediateRefresh() {
        assertTrue(CandidateRefreshPolicy.isCommitLabel("space"));
        assertTrue(CandidateRefreshPolicy.isCommitLabel("⏎"));
        assertTrue(CandidateRefreshPolicy.isCommitLabel("enter"));
        assertFalse(CandidateRefreshPolicy.isCommitLabel("а"));
        assertFalse(CandidateRefreshPolicy.isCommitLabel(""));
        assertFalse(CandidateRefreshPolicy.isCommitLabel(null));
    }

    @Test
    public void nonCommitKeysKeepDebounceDelays() {
        assertEquals(160L, CandidateRefreshPolicy.delayMs(0L, false));
        assertEquals(160L, CandidateRefreshPolicy.delayMs(100_000_000L, false));
        assertEquals(80L, CandidateRefreshPolicy.delayMs(400_000_000L, false));
    }

    @Test
    public void commitIgnoresFastTypingGap() {
        assertEquals(0L, CandidateRefreshPolicy.delayMs(0L, true));
        assertEquals(0L, CandidateRefreshPolicy.delayMs(10_000_000L, true));
        assertEquals(0L, CandidateRefreshPolicy.delayMs(900_000_000L, true));
    }
}
