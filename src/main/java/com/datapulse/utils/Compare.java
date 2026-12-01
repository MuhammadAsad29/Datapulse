package com.datapulse.utils;

import com.datapulse.model.StatsResult;
import java.util.List;

/** Checks that two result lists agree (floating-point tolerance 1e-9, relative). */
public final class Compare {
    private Compare() { }

    public static boolean matches(List<StatsResult> a, List<StatsResult> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            StatsResult x = a.get(i), y = b.get(i);
            if (x.count() != y.count()) return false;
            double[][] pairs = {
                {x.sum(), y.sum()}, {x.mean(), y.mean()}, {x.median(), y.median()}, {x.min(), y.min()},
                {x.max(), y.max()}, {x.range(), y.range()}, {x.popVariance(), y.popVariance()},
                {x.sampleVariance(), y.sampleVariance()}, {x.popStd(), y.popStd()}, {x.sampleStd(), y.sampleStd()}};
            for (double[] p : pairs) if (!close(p[0], p[1])) return false;
        }
        return true;
    }

    private static boolean close(double a, double b) {
        if (Double.isNaN(a) && Double.isNaN(b)) return true;
        if (Double.isNaN(a) || Double.isNaN(b)) return false;
        return Math.abs(a - b) <= 1e-9 * Math.max(1.0, Math.max(Math.abs(a), Math.abs(b)));
    }
}
