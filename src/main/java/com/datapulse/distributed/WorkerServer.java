package com.datapulse.distributed;

import com.datapulse.model.PartialResult;
import com.datapulse.service.StatsKernel;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Module J - WORKER PROCESS. Runs in its OWN JVM (own memory space). It never sees the Master's arrays:
 * the data it works on arrives only as bytes through a localhost socket (distributed memory / message passing).
 *
 * Start manually:  mvn -q exec:java -Dexec.mainClass=com.datapulse.distributed.WorkerServer -Dexec.args="5001"
 */
public final class WorkerServer {
    private WorkerServer() { }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 5001;
        long pid = ProcessHandle.current().pid();
        try (ServerSocket server = new ServerSocket(port, 50, InetAddress.getLoopbackAddress())) {
            log(port, pid, "listening on " + Protocol.HOST + ":" + port);
            boolean running = true;
            while (running) {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(120_000);          // never block forever on a dead master
                    running = handle(socket, port, pid);
                } catch (IOException | RuntimeException e) {
                    log(port, pid, "connection error (worker keeps running): " + e);
                }
            }
            log(port, pid, "shutting down");
        }
    }

    /** @return false when a shutdown command was received. */
    private static boolean handle(Socket socket, int port, long pid) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 1 << 16));
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 1 << 16));
        int cmd = in.readInt();
        switch (cmd) {
            case Protocol.CMD_PING -> {
                out.writeInt(Protocol.STATUS_OK); out.writeLong(pid); out.flush();
                return true;
            }
            case Protocol.CMD_SHUTDOWN -> {
                out.writeInt(Protocol.STATUS_OK); out.writeLong(pid); out.flush();
                return false;
            }
            case Protocol.CMD_COMPUTE -> {
                int n = in.readInt();
                if (n < 0 || n > Protocol.MAX_VALUES) {
                    out.writeInt(Protocol.STATUS_ERROR); out.writeUTF("Invalid value count: " + n); out.flush();
                    return true;
                }
                double[] data = new double[n];              // this array exists ONLY in the worker's memory
                for (int i = 0; i < n; i++) data[i] = in.readDouble();
                log(port, pid, "received " + n + " values, computing...");
                PartialResult p = StatsKernel.compute(data, 0, n);
                out.writeInt(Protocol.STATUS_OK); out.writeLong(pid);
                Protocol.writePartial(out, p);
                out.flush();
                log(port, pid, "partial result sent (count=" + p.stats().count() + ")");
                return true;
            }
            default -> {
                out.writeInt(Protocol.STATUS_ERROR); out.writeUTF("Unknown command " + cmd); out.flush();
                return true;
            }
        }
    }

    private static void log(int port, long pid, String msg) {
        System.out.println("[Worker port " + port + " PID " + pid + "] " + msg);
    }
}
