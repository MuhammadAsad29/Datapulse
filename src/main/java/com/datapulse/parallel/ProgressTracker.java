package com.datapulse.parallel;

import java.util.concurrent.locks.ReentrantLock;

/**
 * SHARED processing counter. Many workers call taskDone() concurrently; "done++" is NOT atomic
 * (read-modify-write), so without the lock two workers could lose an update (race condition).
 * A ReentrantLock makes the increment mutually exclusive.
 */
public final class ProgressTracker {
    private final ReentrantLock lock = new ReentrantLock();
    private int total;
    private int done;

    public void reset(int totalTasks) {
        lock.lock();
        try { total = totalTasks; done = 0; } finally { lock.unlock(); }
    }

    public void taskDone() {
        lock.lock();
        try { done++; } finally { lock.unlock(); }
    }

    public double fraction() {
        lock.lock();
        try { return total == 0 ? 0.0 : (double) done / total; } finally { lock.unlock(); }
    }
}
