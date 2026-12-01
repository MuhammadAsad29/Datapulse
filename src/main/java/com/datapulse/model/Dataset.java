package com.datapulse.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Pattern;

/**
 * Immutable in-memory dataset. The imported data is never modified.
 * Every column is parsed once into a double[] where NaN marks an empty or invalid (non-numeric) cell.
 * Calculations use values(col): the column WITHOUT those cells (they are excluded and counted).
 * The array returned by values(col) is the SHARED, READ-ONLY data used by all worker threads.
 */
public final class Dataset {
    private static final Pattern NUMBER = Pattern.compile("^[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?$");
    public static final int PREVIEW_LIMIT = 1000;

    private final String name;
    private final List<String> columnNames;
    private final List<String[]> previewRows;
    private final int rowCount;
    private final double[][] numeric;       // NaN = empty / invalid
    private final int[] emptyCounts;
    private final int[] invalidCounts;
    private final boolean[] numericColumn;
    private final double[][] compact;       // lazily built, cached

    private Dataset(String name, List<String> columnNames, List<String[]> previewRows, int rowCount,
                    double[][] numeric, int[] emptyCounts, int[] invalidCounts, boolean[] numericColumn) {
        this.name = name; this.columnNames = columnNames; this.previewRows = previewRows;
        this.rowCount = rowCount; this.numeric = numeric; this.emptyCounts = emptyCounts;
        this.invalidCounts = invalidCounts; this.numericColumn = numericColumn;
        this.compact = new double[columnNames.size()][];
    }

    /** Builds a dataset from raw text cells (rows must not contain the header). */
    public static Dataset fromRows(String name, List<String> header, List<String[]> rows) {
        int cols = header.size();
        int n = rows.size();
        double[][] num = new double[cols][n];
        int[] empty = new int[cols];
        int[] invalid = new int[cols];
        for (int r = 0; r < n; r++) {
            String[] row = rows.get(r);
            for (int c = 0; c < cols; c++) {
                String cell = (c < row.length && row[c] != null) ? row[c].trim() : "";
                if (cell.isEmpty()) { num[c][r] = Double.NaN; empty[c]++; continue; }
                double v = Double.NaN;
                if (NUMBER.matcher(cell).matches()) {
                    try { v = Double.parseDouble(cell); } catch (NumberFormatException ignored) { v = Double.NaN; }
                }
                if (Double.isNaN(v) || Double.isInfinite(v)) { num[c][r] = Double.NaN; invalid[c]++; }
                else num[c][r] = v;
            }
        }
        boolean[] isNum = new boolean[cols];
        for (int c = 0; c < cols; c++) {
            int nonEmpty = n - empty[c];
            int valid = nonEmpty - invalid[c];
            // A column is "numerical" when at least 80% of its non-empty cells are valid numbers.
            isNum[c] = valid > 0 && valid >= 0.8 * nonEmpty;
        }
        List<String[]> preview = new ArrayList<>(rows.subList(0, Math.min(n, PREVIEW_LIMIT)));
        return new Dataset(name, Collections.unmodifiableList(new ArrayList<>(header)), preview, n, num, empty, invalid, isNum);
    }

    /** Synthetic random dataset (normally distributed values) for benchmarks. */
    public static Dataset synthetic(String name, int rows, int cols, long seed) {
        Random rnd = new Random(seed);
        List<String> header = new ArrayList<>();
        double[][] num = new double[cols][rows];
        for (int c = 0; c < cols; c++) {
            header.add("Col" + (c + 1));
            for (int r = 0; r < rows; r++) num[c][r] = rnd.nextGaussian() * (10 + 5 * c) + 50 * (c + 1);
        }
        List<String[]> preview = new ArrayList<>();
        for (int r = 0; r < Math.min(rows, PREVIEW_LIMIT); r++) {
            String[] row = new String[cols];
            for (int c = 0; c < cols; c++) row[c] = String.format(Locale.US, "%.4f", num[c][r]);
            preview.add(row);
        }
        boolean[] isNum = new boolean[cols];
        Arrays.fill(isNum, true);
        return new Dataset(name, Collections.unmodifiableList(header), preview, rows, num, new int[cols], new int[cols], isNum);
    }

    /**
     * Valid (non-empty, numeric) values of a column. SHARED READ-ONLY array: workers must never write to it.
     * The method is synchronized only because of the lazy cache; reading the returned array needs no lock.
     */
    public synchronized double[] values(int col) {
        if (compact[col] == null) {
            double[] src = numeric[col];
            int valid = rowCount - emptyCounts[col] - invalidCounts[col];
            if (valid == rowCount) {
                compact[col] = src;
            } else {
                double[] out = new double[valid];
                int k = 0;
                for (double v : src) if (!Double.isNaN(v)) out[k++] = v;
                compact[col] = out;
            }
        }
        return compact[col];
    }

    public String getName() { return name; }
    public List<String> getColumnNames() { return columnNames; }
    public int getColumnCount() { return columnNames.size(); }
    public int getRowCount() { return rowCount; }
    public List<String[]> getPreviewRows() { return previewRows; }
    public boolean isNumeric(int col) { return numericColumn[col]; }
    public int emptyCount(int col) { return emptyCounts[col]; }
    public int invalidCount(int col) { return invalidCounts[col]; }
    public long excluded(int col) { return (long) emptyCounts[col] + invalidCounts[col]; }
}
