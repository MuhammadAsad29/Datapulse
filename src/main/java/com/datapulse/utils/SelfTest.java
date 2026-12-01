package com.datapulse.utils;

import com.datapulse.distributed.DistributedMaster;
import com.datapulse.model.Dataset;
import com.datapulse.model.ProcessingReport;
import com.datapulse.parallel.ArrayDemo;
import com.datapulse.parallel.ParallelProcessor;
import com.datapulse.parallel.ParallelProcessor.Mode;
import com.datapulse.parallel.ParallelProcessor.PriorityMode;
import com.datapulse.parallel.ProgressTracker;
import com.datapulse.parallel.SequentialProcessor;
import com.datapulse.parallel.WorkerMonitor;
import java.util.List;

/**
 * Console self-test (no GUI, no files): checks that sequential, column-wise, row-wise and distributed
 * processing give the same statistics. Run: mvn -q exec:java -Dexec.mainClass=com.datapulse.utils.SelfTest
 */
public final class SelfTest {
    private SelfTest() { }

    public static void main(String[] args) throws Exception {
        Dataset ds = Dataset.synthetic("selftest", 500_000, 3, 7L);
        List<Integer> cols = List.of(0, 1, 2);
        WorkerMonitor mon = new WorkerMonitor();
        ProgressTracker prog = new ProgressTracker();
        int failures = 0;

        ProcessingReport seq = SequentialProcessor.run(ds, cols);
        System.out.printf("Sequential: %.2f ms%n", seq.elapsedMs());
        for (int w : new int[] {1, 2, 4, 7}) {
            for (Mode m : Mode.values()) {
                ProcessingReport par = ParallelProcessor.run(ds, cols, w, m, PriorityMode.MIXED, 0, mon, prog);
                boolean ok = Compare.matches(seq.results(), par.results());
                if (!ok) failures++;
                System.out.printf("%-24s workers=%d  %.2f ms  matches sequential: %s%n", par.label(), w, par.elapsedMs(), ok);
            }
        }
        DistributedMaster master = new DistributedMaster();
        int[] ports = DistributedMaster.DEFAULT_PORTS;
        try {
            master.ensureWorkers(ports, s -> { });
            ProcessingReport dist = master.compute(ds, cols, ports, s -> { });
            boolean ok = Compare.matches(seq.results(), dist.results());
            if (!ok) failures++;
            System.out.printf("%-24s workers=2  %.2f ms  matches sequential: %s%n", "Distributed", dist.elapsedMs(), ok);
        } finally {
            master.stopWorkers(ports, s -> { });
        }
        for (String line : ArrayDemo.runArrays(100_000)) System.out.println(line);
        for (String line : ArrayDemo.runHello(4)) System.out.println(line);
        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : "FAILURES: " + failures);
        if (failures != 0) System.exit(1);
    }
}
