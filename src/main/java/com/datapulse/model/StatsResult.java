package com.datapulse.model;

/** Final statistics of one column. NaN means "not defined" (e.g. sample variance with N = 1). */
public record StatsResult(String column, long count, long excluded, double sum, double mean, double median,
                          double min, double max, double range,
                          double popVariance, double sampleVariance, double popStd, double sampleStd) {

    public static StatsResult from(String column, PartialResult p, long excluded) {
        RunningStats s = p.stats();
        long n = s.count();
        double nan = Double.NaN;
        if (n == 0) return new StatsResult(column, 0, excluded, 0, nan, nan, nan, nan, nan, nan, nan, nan, nan);
        double[] a = p.sorted();
        int mid = (int) (n / 2);
        double median = (n % 2 == 1) ? a[mid] : (a[mid - 1] + a[mid]) / 2.0;
        double popVar = s.m2() / n;                        // sigma^2 = sum(x-mu)^2 / N
        double sampleVar = n > 1 ? s.m2() / (n - 1) : nan; // s^2 = sum(x-xbar)^2 / (N-1)
        return new StatsResult(column, n, excluded, s.sum(), s.mean(), median, s.min(), s.max(),
                s.max() - s.min(), popVar, sampleVar, Math.sqrt(popVar), n > 1 ? Math.sqrt(sampleVar) : nan);
    }
}
