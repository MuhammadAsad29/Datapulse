package com.datapulse.model;

/**
 * Partial result produced by one worker (thread or separate process) for one data partition:
 * mergeable statistics plus the partition's values in sorted order (needed for the exact median).
 */
public record PartialResult(RunningStats stats, double[] sorted) {

    public static PartialResult empty() {
        return new PartialResult(new RunningStats(), new double[0]);
    }

    public static PartialResult merge(PartialResult a, PartialResult b) {
        return new PartialResult(RunningStats.merge(a.stats, b.stats), mergeSorted(a.sorted, b.sorted));
    }

    /** Classic merge step of merge-sort: combines two sorted arrays into one sorted array. */
    private static double[] mergeSorted(double[] a, double[] b) {
        double[] r = new double[a.length + b.length];
        int i = 0, j = 0, k = 0;
        while (i < a.length && j < b.length) r[k++] = (a[i] <= b[j]) ? a[i++] : b[j++];
        while (i < a.length) r[k++] = a[i++];
        while (j < b.length) r[k++] = b[j++];
        return r;
    }
}
