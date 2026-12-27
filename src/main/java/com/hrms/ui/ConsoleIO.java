package com.hrms.ui;

import com.hrms.exception.AppException;
import com.hrms.exception.ValidationException;
import com.hrms.util.DateUtil;
import java.io.Console;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Scanner;

/**
 * Console input/output helper with strict validation and re-prompting (Section 7.1, T9, A12).
 */
public class ConsoleIO {

    private final Scanner scanner;
    private final PrintStream out;
    private final boolean useSystemConsole;
    private boolean passwordFallbackNoticed = false;

    public ConsoleIO() {
        this(System.in, System.out, true);
    }

    public ConsoleIO(InputStream in, PrintStream out) {
        this(in, out, false);
    }

    private ConsoleIO(InputStream in, PrintStream out, boolean useSystemConsole) {
        this.scanner = new Scanner(in);
        this.out = out;
        this.useSystemConsole = useSystemConsole;
    }

    public void println(String text) {
        out.println(text);
    }

    public void printHeader(String title) {
        out.println();
        out.println("=== " + title + " ===");
    }

    public int readChoice(String prompt, int min, int max) {
        while (true) {
            out.print(prompt);
            if (!scanner.hasNextLine()) {
                throw new AppException("Input stream closed.");
            }
            String line = scanner.nextLine().trim();
            try {
                int val = Integer.parseInt(line);
                if (val >= min && val <= max) {
                    return val;
                }
            } catch (NumberFormatException ignored) {
                // fall through to re-prompt
            }
            out.println("Please enter a number between " + min + " and " + max + ".");
        }
    }

    public String readString(String label, boolean required, int maxLen) {
        while (true) {
            out.print(label + ": ");
            String line = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
            if (line.isEmpty()) {
                if (!required) {
                    return null;
                }
                out.println("This field is required.");
                continue;
            }
            if (line.length() > maxLen) {
                out.println("Must be at most " + maxLen + " characters.");
                continue;
            }
            return line;
        }
    }

    public LocalDate readDate(String label, boolean required, boolean allowFuture) {
        while (true) {
            out.print(label + " (YYYY-MM-DD" + (required ? "" : ", blank to skip") + "): ");
            String line = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
            if (line.isEmpty()) {
                if (!required) {
                    return null;
                }
                out.println("Date is required.");
                continue;
            }
            try {
                LocalDate date = DateUtil.parseDate(line);
                if (!allowFuture && date.isAfter(LocalDate.now())) {
                    out.println("Date cannot be in the future.");
                    continue;
                }
                return date;
            } catch (ValidationException e) {
                out.println(e.getMessage());
            }
        }
    }

    public BigDecimal readDecimal(String label, BigDecimal min, BigDecimal max, boolean required) {
        while (true) {
            out.print(label + (required ? ": " : " (optional): "));
            String line = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
            if (line.isEmpty()) {
                if (!required) {
                    return null;
                }
                out.println("Value is required.");
                continue;
            }
            try {
                BigDecimal val = new BigDecimal(line);
                if ((min != null && val.compareTo(min) < 0) || (max != null && val.compareTo(max) > 0)) {
                    out.println("Value must be between " + min + " and " + max + ".");
                    continue;
                }
                return val;
            } catch (NumberFormatException e) {
                out.println("Please enter a valid number.");
            }
        }
    }

    public Integer readInt(String label, Integer min, Integer max, boolean required) {
        while (true) {
            out.print(label + (required ? ": " : " (optional): "));
            String line = scanner.hasNextLine() ? scanner.nextLine().trim() : "";
            if (line.isEmpty()) {
                if (!required) {
                    return null;
                }
                out.println("Value is required.");
                continue;
            }
            try {
                int val = Integer.parseInt(line);
                if ((min != null && val < min) || (max != null && val > max)) {
                    out.println("Value must be between " + min + " and " + max + ".");
                    continue;
                }
                return val;
            } catch (NumberFormatException e) {
                out.println("Please enter a valid integer.");
            }
        }
    }

    public char[] readPassword(String label) {
        Console console = useSystemConsole ? System.console() : null;
        if (console != null) {
            char[] pw = console.readPassword("%s: ", label);
            return pw == null ? new char[0] : pw;
        }
        if (useSystemConsole && !passwordFallbackNoticed) {
            out.println("(Notice: secure console unavailable; password input will be visible.)");
            passwordFallbackNoticed = true;
        }
        out.print(label + ": ");
        String line = scanner.hasNextLine() ? scanner.nextLine() : "";
        return line.toCharArray();
    }

    public boolean confirm(String message) {
        while (true) {
            out.print(message + " (Y/N): ");
            String line = scanner.hasNextLine() ? scanner.nextLine().trim().toUpperCase() : "";
            if ("Y".equals(line) || "YES".equals(line)) {
                return true;
            }
            if ("N".equals(line) || "NO".equals(line)) {
                return false;
            }
            out.println("Please enter Y or N.");
        }
    }
}
