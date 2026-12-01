package com.datapulse.parallel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Module H: threads with different priorities run the SAME CPU-bound job and we record the finish order.
 * Java priorities are only scheduling HINTS: the result may differ from run to run and between operating
 * systems, and on a multi-core CPU with free cores the priority may have no visible effect at all.
 */
public final class PriorityDemo {
    private PriorityDemo() { }

    public record Row(String thread, int priority, int finishOrder, double millis) { }

    private static volatile long sink; // prevents the JIT from removing the busy loop

    public static List<Row> run(int threads, long workUnits) throws InterruptedException {
        int[] priorities = {Thread.MIN_PRIORITY, Thread.NORM_PRIORITY, Thread.MAX_PRIORITY};
        CountDownLatch startSignal = new CountDownLatch(1);
        AtomicInteger finishCounter = new AtomicInteger();
        List<Row> rows = Collections.synchronizedList(new ArrayList<>());
        List<Thread> list = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            int pr = priorities[i % 3];
            Thread t = new Thread(() -> {
                try { startSignal.await(); } catch (InterruptedException e) { return; }
                long t0 = System.nanoTime();
                long acc = 0;
                for (long k = 0; k < workUnits; k++) acc += k ^ (acc >>> 3);
                sink = acc;
                double ms = (System.nanoTime() - t0) / 1_000_000.0;
                rows.add(new Row(Thread.currentThread().getName(), Thread.currentThread().getPriority(),
                        finishCounter.incrementAndGet(), ms));
            }, "Prio-Thread-" + (i + 1));
            t.setPriority(pr);
            list.add(t);
        }
        for (Thread t : list) t.start();
        startSignal.countDown(); // release all threads at (almost) the same moment
        for (Thread t : list) t.join();
        List<Row> sorted = new ArrayList<>(rows);
        sorted.sort(Comparator.comparingInt(Row::finishOrder));
        return sorted;
    }
}
