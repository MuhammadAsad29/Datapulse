package com.datapulse.service;

import com.datapulse.model.Dataset;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Module A: imports CSV (Apache Commons CSV) and Excel .xlsx/.xls (Apache POI).
 * Row 1 is the header. Excel: only the first sheet is read. The source file is opened read-only and never changed.
 * Empty cells and non-numeric text are NOT altered here; Dataset marks them and excludes them from calculations.
 */
public final class DatasetLoader {
    private DatasetLoader() { }

    public static Dataset load(File file) throws IOException {
        if (file == null || !file.isFile()) throw new IOException("File not found: " + file);
        String n = file.getName().toLowerCase(Locale.ROOT);
        if (n.endsWith(".csv") || n.endsWith(".txt")) return loadCsv(file);
        if (n.endsWith(".xlsx") || n.endsWith(".xls")) return loadExcel(file);
        throw new IOException("Unsupported file format. Please choose a .csv, .xlsx or .xls file.");
    }

    private static Dataset loadCsv(File file) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(true).setTrim(true).build();
        List<String[]> all = new ArrayList<>();
        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8);
             CSVParser parser = format.parse(reader)) {
            for (CSVRecord rec : parser) {
                String[] row = new String[rec.size()];
                for (int i = 0; i < row.length; i++) row[i] = rec.get(i);
                all.add(row);
            }
        } catch (RuntimeException e) {
            throw new IOException("The CSV file is malformed: " + e.getMessage(), e);
        }
        return build(file.getName(), all);
    }

    private static Dataset loadExcel(File file) throws IOException {
        List<String[]> all = new ArrayList<>();
        try (Workbook wb = WorkbookFactory.create(file, null, true)) { // read-only
            if (wb.getNumberOfSheets() == 0) throw new IOException("The workbook has no sheets.");
            Sheet sheet = wb.getSheetAt(0);
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            DataFormatter formatter = new DataFormatter(Locale.US);
            for (int r = sheet.getFirstRowNum(); r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                int width = row.getLastCellNum();
                if (width <= 0) continue;
                String[] cells = new String[width];
                boolean any = false;
                for (int c = 0; c < width; c++) {
                    cells[c] = cellText(row.getCell(c), evaluator, formatter);
                    if (!cells[c].isEmpty()) any = true;
                }
                if (any) all.add(cells);
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Could not read the Excel file: " + e.getMessage(), e);
        }
        return build(file.getName(), all);
    }

    private static String cellText(Cell cell, FormulaEvaluator ev, DataFormatter fmt) {
        if (cell == null) return "";
        try {
            CellType type = cell.getCellType();
            if (type == CellType.FORMULA) {
                CellValue cv = ev.evaluate(cell);
                if (cv == null) return "";
                switch (cv.getCellType()) {
                    case NUMERIC: return BigDecimal.valueOf(cv.getNumberValue()).toPlainString();
                    case STRING: return cv.getStringValue();
                    case BOOLEAN: return String.valueOf(cv.getBooleanValue());
                    default: return "";
                }
            }
            if (type == CellType.NUMERIC && !DateUtil.isCellDateFormatted(cell)) {
                return BigDecimal.valueOf(cell.getNumericCellValue()).toPlainString();
            }
            return fmt.formatCellValue(cell);
        } catch (RuntimeException e) {
            return ""; // unreadable cell is treated as empty
        }
    }

    private static Dataset build(String name, List<String[]> all) throws IOException {
        if (all.isEmpty()) throw new IOException("The file is empty.");
        int width = 0;
        for (String[] r : all) width = Math.max(width, r.length);
        if (width == 0) throw new IOException("The file has no columns.");
        String[] first = all.get(0);
        if (first.length > 0 && first[0] != null) first[0] = first[0].replace("\uFEFF", ""); // strip BOM
        List<String> header = new ArrayList<>();
        for (int c = 0; c < width; c++) {
            String h = (c < first.length && first[c] != null) ? first[c].trim() : "";
            header.add(h.isEmpty() ? "Column " + (c + 1) : h);
        }
        List<String[]> rows = new ArrayList<>(all.subList(1, all.size()));
        if (rows.isEmpty()) throw new IOException("The file contains a header but no data rows.");
        return Dataset.fromRows(name, header, rows);
    }
}
