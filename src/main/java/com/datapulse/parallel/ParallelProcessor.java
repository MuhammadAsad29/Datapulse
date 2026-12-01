package com.datapulse.parallel;

import com.datapulse.model.Dataset;
import com.datapulse.model.PartialResult;
import com.datapulse.model.ProcessingReport;
import com.datapulse.model.StatsResult;
import com.datapulse.service.StatsKernel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Modules D, E, F, G, H: shared-memory parallel processing with a master/worker design.
 *
 * MASTER (the calling thread): splits the work into tasks, submits them to a fixed pool of worker threads,
 * waits for the Futures, merges the partial results (Chan merge) and builds the final statistics.
 *
 * WORKERS (pool threads): each runs StatsKernel on its assigned data and stores a partial result.
 *
 * SHARED between workers: the column arrays (read-only), the ResultCollector, the ProgressTracker and the WorkerMonitor.
 * LOCAL to a worker: the copied/sorted partition and its RunningStats (see StatsKernel).
 */
public final class ParallelProcessor {
    private ParallelProcessor() { }

    public enum Mode { COLUMN_WISE, ROW_WISE }

    public enum PriorityMode {
        ALL_NORMAL("All NORM_PRIORITY (5)"), ALL_MIN("All MIN_PRIORITY (1)"),
        ALL_MAX("All MAX_PRIORITY (10)"), MIXED("Mixed MIN / NORM / MAX");
        private final String label;
        PriorityMode(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    /**
     * SHARED result collection. Workers add partial results concurrently, so add() is synchronized.
     * Without it two workers could modify the same HashMap/TreeMap at once and corrupt it (race condition).
     * Partials are keyed by partition index so the merge order is always the same (deterministic).
     */
    private static final class ResultCollector {
        private final Map<Integer, TreeMap<Integer, PartialResult>> parts = new HashMap<>();

        synchronized void add(int column, int part, PartialResult p) {
            parts.computeIfAbsent(column, k -> new TreeMap<>()).put(part, p);
        }

        synchronized PartialResult merged(int column) {
            PartialResult m = PartialResult.empty();
            TreeMap<Integer, PartialResult> t = parts.get(column);
            if (t != null) for (PartialResult p : t.values()) m = PartialResult.merge(m, p);
            return m;
        }
    }

    static int priorityFor(PriorityMode m, int index) {
        return switch (m) {
            case ALL_MIN -> Thread.MIN_PRIORITY;
            case ALL_MAX -> Thread.MAX_PRIORITY;
            case MIXED -> (index % 3 == 0) ? Thread.MIN_PRIORITY : (index % 3 == 1) ? Thread.NORM_PRIORITY : Thread.MAX_PRIORITY;
            default -> Thread.NORM_PRIORITY;
        };
    }

    /**
     * @param delayMs optional artificial delay per task (0 = none). Only for watching threads in the monitor;
     *                it of course makes the measured time longer.
     */
    public static ProcessingReport run(Dataset ds, List<Integer> cols, int workers, Mode mode, PriorityMode pm,
                                       long delayMs, WorkerMonitor monitor, ProgressTracker progress) throws Exception {
        if (workers < 1) throw new IllegalArgumentException("At least one worker is required.");

        // Shared read-only data (no copy per worker). Prepared before the timer starts.
        double[][] data = new double[cols.size()][];
        long values = 0;
        for (int i = 0; i < cols.size(); i++) { data[i] = ds.values(cols.get(i)); values += data[i].length; }

        monitor.clear();
        ResultCollector collector = new ResultCollector();
        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < cols.size(); i++) {
            String name = ds.getColumnNames().get(cols.get(i));
            double[] col = data[i];
            if (mode == Mode.COLUMN_WISE) {
                tasks.add(task(monitor, progress, collector, i, 0, "Column '" + name + "' (all rows)", col, 0, col.length, delayMs));
            } else {
                int parts = Math.max(1, Math.min(workers, col.length));
                for (int p = 0; p < parts; p++) {
                    int from = (int) ((long) col.length * p / parts);
                    int to = (int) ((long) col.length * (p + 1) / parts);
                    tasks.add(task(monitor, progress, collector, i, p,
                            "Column '" + name + "' rows [" + from + ", " + to + ")", col, from, to, delayMs));
                }
            }
        }
        progress.reset(tasks.size());

        ThreadFactory factory = new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(); // atomic: safe without a lock
            @Override public Thread newThread(Runnable r) {
                int idx = counter.getAndIncrement();
                Thread t = new Thread(r, "DP-Worker-" + (idx + 1));
                t.setDaemon(true);
                t.setPriority(priorityFor(pm, idx)); // only a scheduling HINT to the OS
                monitor.register(t);
                return t;
            }
        };

        List<StatsResult> results = new ArrayList<>();
        double ms;
        ExecutorService pool = Executors.newFixedThreadPool(workers, factory);
        try {
            long t0 = System.nanoTime(); // includes thread creation + synchronization overhead on purpose
            List<Future<Void>> futures = new ArrayList<>();
            for (Callable<Void> c : tasks) futures.add(pool.submit(c));
            for (Future<Void> f : futures) {
                try { f.get(); }
                catch (ExecutionException e) { throw new Exception("Worker failed: " + e.getCause(), e.getCause()); }
            }
            for (int i = 0; i < cols.size(); i++) {
                results.add(StatsResult.from(ds.getColumnNames().get(cols.get(i)), collector.merged(i), ds.excluded(cols.get(i))));
            }
            ms = (System.nanoTime() - t0) / 1_000_000.0;
        } finally {
            pool.shutdown();
            pool.awaitTermination(10, TimeUnit.SECONDS); // so the monitor can show TERMINATED
        }
        String label = (mode == Mode.COLUMN_WISE) ? "Parallel (column-wise)" : "Parallel (row-wise)";
        return new ProcessingReport(label, results, ms, workers, values);
    }

    private static Callable<Void> task(WorkerMonitor monitor, ProgressTracker progress, ResultCollector collector,
                                       int column, int part, String description, double[] shared, int from, int to, long delayMs) {
        return () -> {
            monitor.update(description, "Running");
            if (delayMs > 0) Thread.sleep(delayMs);
            PartialResult p = StatsKernel.compute(shared, from, to); // reads shared array, works on local copy
            collector.add(column, part, p);                           // synchronized
            progress.taskDone();                                      // lock-protected
            monitor.update(description, "Finished - idle, waiting for next task");
            return null;
        };
    }
}
