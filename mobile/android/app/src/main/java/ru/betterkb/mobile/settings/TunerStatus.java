package ru.betterkb.mobile.settings;

import org.json.JSONObject;

/**
 * Bounded aggregate tuner snapshot. Carries counters only; never user text.
 * The native engine enforces privacy (incognito / allows_learning) and is
 * disabled by default; {@link #allowsSignalCollection(boolean, boolean)}
 * mirrors the same policy for UI status display.
 */
public final class TunerStatus {
    public final boolean enabled;
    public final long acceptedCorrections;
    public final long manualPicks;
    public final long undos;
    public final long reverts;
    public final long backspacesAfterCommit;
    public final long windowSignals;
    public final long totalSignals;
    public final long decaySteps;
    public final long applies;
    public final long lastDeltaMilli;

    public TunerStatus(boolean enabled, long acceptedCorrections, long manualPicks,
            long undos, long reverts, long backspacesAfterCommit, long windowSignals,
            long totalSignals, long decaySteps, long applies, long lastDeltaMilli) {
        this.enabled = enabled;
        this.acceptedCorrections = Math.max(0L, acceptedCorrections);
        this.manualPicks = Math.max(0L, manualPicks);
        this.undos = Math.max(0L, undos);
        this.reverts = Math.max(0L, reverts);
        this.backspacesAfterCommit = Math.max(0L, backspacesAfterCommit);
        this.windowSignals = Math.max(0L, windowSignals);
        this.totalSignals = Math.max(0L, totalSignals);
        this.decaySteps = Math.max(0L, decaySteps);
        this.applies = Math.max(0L, applies);
        this.lastDeltaMilli = lastDeltaMilli;
    }

    public static TunerStatus defaults() {
        return new TunerStatus(false, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public static TunerStatus fromJson(JSONObject o) {
        if (o == null) return defaults();
        return new TunerStatus(
                o.optBoolean("enabled", false),
                o.optLong("accepted_corrections", 0L),
                o.optLong("manual_picks", 0L),
                o.optLong("undos", 0L),
                o.optLong("reverts", 0L),
                o.optLong("backspaces_after_commit", 0L),
                o.optLong("window_signals", 0L),
                o.optLong("total_signals", 0L),
                o.optLong("decay_steps", 0L),
                o.optLong("applies", 0L),
                o.optLong("last_delta_milli", 0L));
    }

    public long positiveSignals() {
        return acceptedCorrections + manualPicks;
    }

    public long negativeSignals() {
        return undos + reverts + backspacesAfterCommit;
    }

    public long sampleSize() {
        return positiveSignals() + negativeSignals();
    }

    public static boolean allowsSignalCollection(boolean tunerEnabled,
            boolean allowsLearning, boolean incognito) {
        return tunerEnabled && allowsLearning && !incognito;
    }
}
