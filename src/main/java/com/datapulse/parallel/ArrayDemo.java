package com.datapulse.parallel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Modules K and L: small educational demonstrations with plain Java threads.
 */
public final class ArrayDemo {
    private ArrayDemo() { }

    /** Module K: several arrays processed by different threads. */
    public static List<String> runArrays(int size) throws InterruptedException {
        Random rnd = new Random(42);
        double[] a = new double[size], b = new double[size], c = new double[size];
        for (int i = 0; i < size; i++) { a[i] = rnd.nextInt(100); b[i] = rnd.nextInt(100); c[i] = rnd.nextInt(100); }
        double[] added = new double[size];   // written by two threads, but each thread writes a DIFFERENT half
        double[] out = new double[4];        // each thread writes its OWN slot -> no race, no lock needed
        List<String> log = Collections.synchronizedList(new ArrayList<>()); // shared log: synchronized list

        Thread tSum = new Thread(() -> {
            double s = 0; for (double v : a) s += v;
            out[0] = s; log.add("Thread Array-A-Sum: sum(A) = " + s);
        }, "Array-A-Sum");
        Thread tMinMax = new Thread(() -> {
            double mn = Double.MAX_VALUE, mx = -Double.MAX_VALUE;
            for (double v : b) { if (v < mn) mn = v; if (v > mx) mx = v; }
            out[1] = mn; out[2] = mx; log.add("Thread Array-B-MinMax: min(B) = " + mn + ", max(B) = " + mx);
        }, "Array-B-MinMax");
        Thread tAvg = new Thread(() -> {
            double s = 0; for (double v : c) s += v;
            out[3] = s / c.length; log.add("Thread Array-C-Avg: average(C) = " + out[3]);
        }, "Array-C-Avg");
        int half = size / 2;
        Thread tAdd1 = new Thread(() -> {
            for (int i = 0; i < half; i++) added[i] = a[i] + b[i];
            log.add("Thread Add-Part-1: added elements [0, " + half + ")");
        }, "Add-Part-1");
        Thread tAdd2 = new Thread(() -> {
            for (int i = half; i < size; i++) added[i] = a[i] + b[i];
            log.add("Thread Add-Part-2: added elements [" + half + ", " + size + ")");
        }, "Add-Part-2");

        Thread[] all = {tSum, tMinMax, tAvg, tAdd1, tAdd2};
        for (Thread t : all) t.start();
        for (Thread t : all) t.join(); // join() also guarantees the results written by the threads are visible here

        // Combine / verify on the main thread
        boolean ok = true;
        double checkSum = 0;
        for (int i = 0; i < size; i++) { if (added[i] != a[i] + b[i]) ok = false; checkSum += a[i]; }
        log.add("Main thread: element-wise C = A + B correct: " + ok);
        log.add("Main thread: sequential check of sum(A) = " + checkSum + " (thread result " + out[0] + ")");
        log.add("Main thread: combined result sum(A) / average(C) = " + (out[0] / out[3]));
        return new ArrayList<>(log);
    }

    /** Module L: Java-thread equivalent of the basic OpenMP "parallel hello" lab (NOT the OpenMP library). */
    public static List<String> runHello(int threads) throws InterruptedException {
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        Thread[] ts = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            final int id = i;
            ts[i] = new Thread(() -> {
                String m = "Hello from thread " + id + " (Java thread id " + Thread.currentThread().getId()
                        + ", name " + Thread.currentThread().getName() + ")";
                System.out.println(m);
                log.add(m);
            }, "Hello-Thread-" + i);
        }
        for (Thread t : ts) t.start();
        for (Thread t : ts) t.join();
        return new ArrayList<>(log);
    }
}
