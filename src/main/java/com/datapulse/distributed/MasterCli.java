package com.datapulse.distributed;

import com.datapulse.model.Dataset;
import com.datapulse.model.ProcessingReport;
import com.datapulse.model.StatsResult;
import com.datapulse.service.DatasetLoader;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/**
 * Module J - command-line MASTER (no GUI). Usage:
 *   MasterCli                       -> uses a synthetic 1,000,000-value column
 *   MasterCli data.csv [columnIdx]  -> uses a column (0-based) of a CSV/Excel file; default = first numeric column
 * Workers already running on ports 5001/5002 are reused; missing ones are launched automatically.
 * At the end a shutdown command is sent to both workers.
 */
public final class MasterCli {
    private MasterCli() { }

    public static void main(String[] args) throws Exception {
        Dataset ds = args.length > 0 ? DatasetLoader.load(new File(args[0]))
                : Dataset.synthetic("synthetic", 1_000_000, 1, 42L);
        int col = -1;
        if (args.length > 1) col = Integer.parseInt(args[1]);
        else for (int c = 0; c < ds.getColumnCount(); c++) if (ds.isNumeric(c)) { col = c; break; }
        if (col < 0 || col >= ds.getColumnCount() || !ds.isNumeric(col)) {
            System.err.println("No valid numeric column selected.");
            return;
        }
        Consumer<String> log = System.out::println;
        DistributedMaster master = new DistributedMaster();
        int[] ports = DistributedMaster.DEFAULT_PORTS;
        try {
            master.ensureWorkers(ports, log);
            ProcessingReport r = master.compute(ds, List.of(col), ports, log);
            StatsResult s = r.results().get(0);
            System.out.println("=== FINAL (merged by master) ===");
            System.out.printf("Column %s | count=%d excluded=%d%n", s.column(), s.count(), s.excluded());
            System.out.printf("sum=%.6f mean=%.6f median=%.6f min=%.6f max=%.6f range=%.6f%n",
                    s.sum(), s.mean(), s.median(), s.min(), s.max(), s.range());
            System.out.printf("population: var=%.6f std=%.6f | sample: var=%.6f std=%.6f%n",
                    s.popVariance(), s.popStd(), s.sampleVariance(), s.sampleStd());
            System.out.printf("time = %.2f ms with %d worker processes%n", r.elapsedMs(), r.workers());
        } finally {
            master.stopWorkers(ports, log);
        }
    }
}
