package com.datapulse.distributed;

import com.datapulse.model.Dataset;
import com.datapulse.model.PartialResult;
import com.datapulse.model.ProcessingReport;
import com.datapulse.model.StatsResult;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URISyntaxException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Module J - MASTER side. Starts (or connects to) the worker processes, splits each column into one partition
 * per worker, sends partitions through sockets, receives partial results and merges them.
 * The master uses one thread per worker only so that the socket conversations run concurrently.
 */
public final class DistributedMaster {
    public static final int[] DEFAULT_PORTS = {5001, 5002};
    private static final int CONNECT_TIMEOUT_MS = 3000;
    private static final int READ_TIMEOUT_MS = 120_000;

    private final List<Process> launched = new ArrayList<>();
    private final List<Integer> launchedPorts = new ArrayList<>();

    private record WorkerReply(long pid, PartialResult partial, double millis) { }

    /** Makes sure a worker process listens on every port: reuses running ones, launches missing ones. */
    public synchronized void ensureWorkers(int[] ports, Consumer<String> log) throws IOException, InterruptedException {
        for (int port : ports) {
            long pid = ping(port);
            if (pid >= 0) { log.accept("Master: worker already running on port " + port + " (PID " + pid + ")"); continue; }
            String exe = System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java";
            String java = Paths.get(System.getProperty("java.home"), "bin", exe).toString();
            String workerLocation;
            try {
                workerLocation = Paths.get(WorkerServer.class.getProtectionDomain().getCodeSource()
                        .getLocation().toURI()).toString();
            } catch (URISyntaxException | NullPointerException e) {
                throw new IOException("Unable to locate the worker classes for the worker process.", e);
            }
            String classPath = workerLocation + File.pathSeparator + System.getProperty("java.class.path");
            ProcessBuilder pb = new ProcessBuilder(java, "-cp", classPath,
                    WorkerServer.class.getName(), String.valueOf(port));
            pb.inheritIO();
            launched.add(pb.start());
            launchedPorts.add(port);
            log.accept("Master: launched a new worker JVM for port " + port);
        }
        for (int port : ports) {
            long pid = -1;
            for (int i = 0; i < 50 && pid < 0; i++) {
                pid = ping(port);
                if (pid < 0) Thread.sleep(200);
            }
            if (pid < 0) throw new IOException("Worker on port " + port + " did not start within 10 seconds.");
            log.accept("Master: worker on port " + port + " is ready (PID " + pid + ")");
        }
    }

    private long ping(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(Protocol.HOST, port), 500);
            s.setSoTimeout(2000);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            DataInputStream in = new DataInputStream(s.getInputStream());
            out.writeInt(Protocol.CMD_PING); out.flush();
            return in.readInt() == Protocol.STATUS_OK ? in.readLong() : -1;
        } catch (IOException e) {
            return -1;
        }
    }

    public ProcessingReport compute(Dataset ds, List<Integer> cols, int[] ports, Consumer<String> log) throws Exception {
        double[][] data = new double[cols.size()][];
        long values = 0;
        for (int i = 0; i < cols.size(); i++) { data[i] = ds.values(cols.get(i)); values += data[i].length; }

        List<StatsResult> results = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(ports.length);
        double ms;
        try {
            long t0 = System.nanoTime();
            for (int i = 0; i < cols.size(); i++) {
                double[] col = data[i];
                int n = col.length;
                log.accept("Master: column '" + ds.getColumnNames().get(cols.get(i)) + "' (" + n + " values) split into "
                        + ports.length + " partitions");
                List<Future<WorkerReply>> futures = new ArrayList<>();
                for (int p = 0; p < ports.length; p++) {
                    int from = (int) ((long) n * p / ports.length);
                    int to = (int) ((long) n * (p + 1) / ports.length);
                    if (to <= from) continue;
                    int port = ports[p];
                    futures.add(pool.submit(() -> request(port, col, from, to, log)));
                }
                PartialResult merged = PartialResult.empty();
                for (Future<WorkerReply> f : futures) {
                    try { merged = PartialResult.merge(merged, f.get().partial()); }
                    catch (ExecutionException e) { throw new IOException("Worker communication failed: " + e.getCause().getMessage(), e.getCause()); }
                }
                results.add(StatsResult.from(ds.getColumnNames().get(cols.get(i)), merged, ds.excluded(cols.get(i))));
            }
            ms = (System.nanoTime() - t0) / 1_000_000.0;
        } finally {
            pool.shutdown();
            pool.awaitTermination(5, TimeUnit.SECONDS);
        }
        return new ProcessingReport("Distributed (" + ports.length + " worker processes)", results, ms, ports.length, values);
    }

    private WorkerReply request(int port, double[] data, int from, int to, Consumer<String> log) throws IOException {
        IOException last = new IOException("no attempt made");
        for (int attempt = 1; attempt <= 2; attempt++) {          // one automatic retry
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(Protocol.HOST, port), CONNECT_TIMEOUT_MS);
                s.setSoTimeout(READ_TIMEOUT_MS);
                DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream(), 1 << 16));
                DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream(), 1 << 16));
                long t0 = System.nanoTime();
                out.writeInt(Protocol.CMD_COMPUTE);
                out.writeInt(to - from);
                for (int i = from; i < to; i++) out.writeDouble(data[i]);
                out.flush();
                log.accept("Master -> worker port " + port + ": sent " + (to - from) + " values");
                if (in.readInt() != Protocol.STATUS_OK) throw new IOException("Worker reported error: " + in.readUTF());
                long pid = in.readLong();
                PartialResult p = Protocol.readPartial(in);
                double ms = (System.nanoTime() - t0) / 1_000_000.0;
                log.accept(String.format("Worker port %d (PID %d) -> Master: partial count=%d mean=%.6f (round trip %.1f ms)",
                        port, pid, p.stats().count(), p.stats().mean(), ms));
                return new WorkerReply(pid, p, ms);
            } catch (IOException e) {
                last = e;
                log.accept("Master: attempt " + attempt + " to port " + port + " failed: " + e.getMessage());
            }
        }
        throw last;
    }

    /** Sends a shutdown command to every port and waits for the processes this master launched. */
    public synchronized void stopWorkers(int[] ports, Consumer<String> log) {
        for (int port : ports) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(Protocol.HOST, port), 1000);
                s.setSoTimeout(2000);
                DataOutputStream out = new DataOutputStream(s.getOutputStream());
                DataInputStream in = new DataInputStream(s.getInputStream());
                out.writeInt(Protocol.CMD_SHUTDOWN); out.flush();
                in.readInt();
                log.accept("Master: shutdown sent to worker on port " + port);
            } catch (IOException e) {
                log.accept("Master: worker on port " + port + " not reachable (already stopped?)");
            }
        }
        for (Process p : launched) {
            try { if (!p.waitFor(3, TimeUnit.SECONDS)) p.destroy(); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); p.destroy(); }
        }
        launched.clear();
        launchedPorts.clear();
    }

    /** Called when the application closes: stops only workers that this application started itself. */
    public synchronized void stopLaunchedWorkers() {
        if (launchedPorts.isEmpty()) return;
        int[] ports = launchedPorts.stream().mapToInt(Integer::intValue).toArray();
        stopWorkers(ports, s -> { });
    }
}
