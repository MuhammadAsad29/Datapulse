package com.datapulse.parallel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SHARED resource: a registry of worker threads and their task/status, written by the workers and
 * read by the GUI monitor. All access goes through synchronized methods so a reader never sees a
 * half-updated table (prevents race conditions between workers and the GUI timer).
 * The GUI reads Thread.getState() / isAlive() / getName() / getPriority() from the registered threads.
 */
public final class WorkerMonitor {

    /** Immutable snapshot of one worker, safe to hand to the JavaFX thread. */
    public record WorkerRow(String name, String task, String state, boolean alive, int priority, String status) { }

    private static final class Rec {
        final Thread thread;
        String task = "(no task yet)";
        String status = "Created";
        Rec(Thread t) { thread = t; }
    }

    private final Map<Thread, Rec> records = new LinkedHashMap<>();

    public synchronized void clear() { records.clear(); }

    public synchronized void register(Thread t) { records.put(t, new Rec(t)); }

    /** Called by a worker thread to publish what it is doing. */
    public synchronized void update(String task, String status) {
        Rec r = records.get(Thread.currentThread());
        if (r != null) { r.task = task; r.status = status; }
    }

    public synchronized List<WorkerRow> snapshot() {
        List<WorkerRow> rows = new ArrayList<>();
        for (Rec r : records.values()) {
            Thread t = r.thread;
            rows.add(new WorkerRow(t.getName(), r.task, t.getState().toString(), t.isAlive(), t.getPriority(), r.status));
        }
        return rows;
    }

    /** Number of registered worker threads that are currently alive. */
    public synchronized int activeCount() {
        int n = 0;
        for (Rec r : records.values()) if (r.thread.isAlive()) n++;
        return n;
    }
}
