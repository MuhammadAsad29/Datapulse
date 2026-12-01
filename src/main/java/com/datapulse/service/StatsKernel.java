package com.datapulse.service;

import com.datapulse.model.PartialResult;
import com.datapulse.model.RunningStats;
import java.util.Arrays;

/**
 * The single calculation routine used by EVERY mode (sequential, threads, remote worker processes),
 * which guarantees that all modes use identical, mathematically correct formulas.
 */
public final class StatsKernel {
    private StatsKernel() { }

    /**
     * Computes statistics for data[from, to). The shared array is only READ; the sorted copy is LOCAL to
     * the calling worker, so no synchronization is needed inside this method.
     */
    public static PartialResult compute(double[] data, int from, int to) {
        double[] local = Arrays.copyOfRange(data, from, to);
        RunningStats rs = new RunningStats();
        for (double x : local) rs.add(x);
        Arrays.sort(local);
        return new PartialResult(rs, local);
    }
}
