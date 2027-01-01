package ru.betterkb.mobile.engine;

/** Pure scheduling policy for delayed candidate recomputation. */
final class CandidateRefreshPolicy {
    static final long DELAY_MS = 80L;
    static final long DELAY_FAST_MS = 160L;
    static final long DELAY_COMMIT_MS = 0L;
    static final long FAST_TYPING_GAP_NS = 250_000_000L;

    private CandidateRefreshPolicy() {}

    static boolean isCommitLabel(String label) {
        return "space".equals(label) || "⏎".equals(label) || "enter".equals(label);
    }

    static long delayMs(long gapNanos, boolean commit) {
        if (commit) return DELAY_COMMIT_MS;
        return gapNanos < FAST_TYPING_GAP_NS ? DELAY_FAST_MS : DELAY_MS;
    }
}
