package com.datapulse.model;

/**
 * Mergeable running statistics (Welford's online algorithm + Chan's parallel merge).
 *
 * Each worker builds its own RunningStats over its partition; the master then merges them with
 * {@link #merge}. Variances are NEVER averaged: the merge uses the exact formula
 *   delta = meanB - meanA
 *   mean  = meanA + delta * nB / n
 *   M2    = M2A + M2B + delta^2 * nA * nB / n
 * where M2 = sum of squared deviations from the mean.
 * This object is local to one worker while it is being filled, so it needs no locking.
 */
public final class RunningStats {
    private long count;
    private double mean;
    private double m2;
    private double sum;
    private double min = Double.POSITIVE_INFINITY;
    private double max = Double.NEGATIVE_INFINITY;

    public RunningStats() { }

    public RunningStats(long count, double mean, double m2, double sum, double min, double max) {
        this.count = count; this.mean = mean; this.m2 = m2; this.sum = sum; this.min = min; this.max = max;
    }

    /** Welford update for one value. */
    public void add(double x) {
        count++;
        double delta = x - mean;
        mean += delta / count;
        m2 += delta * (x - mean);
        sum += x;
        if (x < min) min = x;
        if (x > max) max = x;
    }

    /** Chan et al. pairwise merge. Returns a new object; inputs are not modified. */
    public static RunningStats merge(RunningStats a, RunningStats b) {
        if (a.count == 0) return new RunningStats(b.count, b.mean, b.m2, b.sum, b.min, b.max);
        if (b.count == 0) return new RunningStats(a.count, a.mean, a.m2, a.sum, a.min, a.max);
        long n = a.count + b.count;
        double delta = b.mean - a.mean;
        double mean = a.mean + delta * ((double) b.count / n);
        double m2 = a.m2 + b.m2 + delta * delta * ((double) a.count * (double) b.count / n);
        return new RunningStats(n, mean, m2, a.sum + b.sum, Math.min(a.min, b.min), Math.max(a.max, b.max));
    }

    public long count() { return count; }
    public double mean() { return mean; }
    public double m2() { return m2; }
    public double sum() { return sum; }
    public double min() { return min; }
    public double max() { return max; }
}
