package com.datapulse.distributed;

import com.datapulse.model.PartialResult;
import com.datapulse.model.RunningStats;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Wire protocol between Master and Worker processes (binary, via DataInput/OutputStream, big-endian).
 *
 * Request : int command
 *           CMD_COMPUTE : int n, then n doubles
 *           CMD_PING / CMD_SHUTDOWN : nothing more
 * Response: int status (0 = OK, 1 = ERROR)
 *           ERROR : UTF message
 *           PING/SHUTDOWN OK : long workerPid
 *           COMPUTE OK : long workerPid, partial result (count, mean, M2, sum, min, max, int n, n sorted doubles)
 */
public final class Protocol {
    private Protocol() { }

    public static final String HOST = "127.0.0.1";
    public static final int CMD_COMPUTE = 1;
    public static final int CMD_SHUTDOWN = 2;
    public static final int CMD_PING = 3;
    public static final int STATUS_OK = 0;
    public static final int STATUS_ERROR = 1;
    public static final int MAX_VALUES = 50_000_000;

    public static void writePartial(DataOutputStream out, PartialResult p) throws IOException {
        RunningStats s = p.stats();
        out.writeLong(s.count());
        out.writeDouble(s.mean());
        out.writeDouble(s.m2());
        out.writeDouble(s.sum());
        out.writeDouble(s.min());
        out.writeDouble(s.max());
        out.writeInt(p.sorted().length);
        for (double d : p.sorted()) out.writeDouble(d);
    }

    public static PartialResult readPartial(DataInputStream in) throws IOException {
        long count = in.readLong();
        double mean = in.readDouble(), m2 = in.readDouble(), sum = in.readDouble();
        double min = in.readDouble(), max = in.readDouble();
        int n = in.readInt();
        if (n < 0 || n > MAX_VALUES) throw new IOException("Invalid partial result size: " + n);
        double[] a = new double[n];
        for (int i = 0; i < n; i++) a[i] = in.readDouble();
        return new PartialResult(new RunningStats(count, mean, m2, sum, min, max), a);
    }
}
