package com.datapulse.parallel;

import com.datapulse.model.Dataset;
import com.datapulse.model.PartialResult;
import com.datapulse.model.ProcessingReport;
import com.datapulse.model.StatsResult;
import com.datapulse.service.StatsKernel;
import java.util.ArrayList;
import java.util.List;

/** Module C: one thread processes all selected columns one after another. */
public final class SequentialProcessor {
    private SequentialProcessor() { }

    public static ProcessingReport run(Dataset ds, List<Integer> cols) {
        // Preparing the arrays is not part of the measured calculation time (same rule as the parallel mode).
        double[][] data = new double[cols.size()][];
        long values = 0;
        for (int i = 0; i < cols.size(); i++) { data[i] = ds.values(cols.get(i)); values += data[i].length; }

        long t0 = System.nanoTime();
        List<StatsResult> results = new ArrayList<>();
        for (int i = 0; i < cols.size(); i++) {
            PartialResult p = StatsKernel.compute(data[i], 0, data[i].length);
            results.add(StatsResult.from(ds.getColumnNames().get(cols.get(i)), p, ds.excluded(cols.get(i))));
        }
        double ms = (System.nanoTime() - t0) / 1_000_000.0;
        return new ProcessingReport("Sequential", results, ms, 1, values);
    }
}
