package com.hrms.ui;

import com.hrms.model.Page;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * 10-row console pager supporting Next (N), Previous (P), and Back (0) (Section 7.1).
 */
public final class Pager {

    private Pager() {}

    public static <T> void browse(ConsoleIO io, String title, String[] headers,
                                  IntFunction<Page<T>> pageLoader,
                                  Function<T, String[]> rowMapper) {
        int page = 1;
        while (true) {
            Page<T> result = pageLoader.apply(page);
            List<T> items = result.items();
            io.printHeader(title + " (Page " + page + ")");
            List<String[]> rows = items.stream().map(rowMapper).toList();
            TablePrinter.print(io, headers, rows);
            io.println("N: Next page | P: Previous page | 0: Back");
            String cmd = io.readString("Command", true, 10).toUpperCase();
            if ("0".equals(cmd)) {
                return;
            } else if ("N".equals(cmd)) {
                if (!result.hasNext()) {
                    io.println("Already on the last page.");
                } else {
                    page++;
                }
            } else if ("P".equals(cmd)) {
                if (page == 1) {
                    io.println("Already on the first page.");
                } else {
                    page--;
                }
            } else {
                io.println("Invalid command. Enter N, P, or 0.");
            }
        }
    }
}
