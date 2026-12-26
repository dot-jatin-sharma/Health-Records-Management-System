package com.hrms.ui;

import java.util.List;

/**
 * Column-aligned table formatter for console output (Section 7.1).
 */
public final class TablePrinter {

    private TablePrinter() {}

    public static void print(ConsoleIO io, String[] headers, List<String[]> rows) {
        if (rows == null || rows.isEmpty()) {
            io.println("(No records found)");
            return;
        }
        int cols = headers.length;
        int[] widths = new int[cols];
        for (int c = 0; c < cols; c++) {
            widths[c] = headers[c] == null ? 0 : headers[c].length();
        }
        for (String[] row : rows) {
            for (int c = 0; c < cols && c < row.length; c++) {
                int len = row[c] == null ? 0 : row[c].length();
                if (len > widths[c]) {
                    widths[c] = len;
                }
            }
        }

        io.println(formatRow(headers, widths));
        io.println(separator(widths));
        for (String[] row : rows) {
            io.println(formatRow(row, widths));
        }
    }

    private static String formatRow(String[] row, int[] widths) {
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < widths.length; c++) {
            if (c > 0) {
                sb.append(" | ");
            }
            String val = (c < row.length && row[c] != null) ? row[c] : "";
            sb.append(String.format("%-" + widths[c] + "s", val));
        }
        return sb.toString();
    }

    private static String separator(int[] widths) {
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < widths.length; c++) {
            if (c > 0) {
                sb.append("-+-");
            }
            sb.append("-".repeat(widths[c]));
        }
        return sb.toString();
    }
}
