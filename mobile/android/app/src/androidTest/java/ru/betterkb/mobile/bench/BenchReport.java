package ru.betterkb.mobile.bench;

import android.util.Log;

/** Shared output for instrumentation performance benchmarks. */
public final class BenchReport {
    public static final String TAG = "BKB_BENCH";

    private BenchReport() {}

    public static void record(String scenario, int iterations, long totalNs) {
        Log.i(TAG, scenario + "\titers=" + iterations + "\tns=" + totalNs);
    }
}
