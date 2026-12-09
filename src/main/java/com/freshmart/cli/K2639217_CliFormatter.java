package com.freshmart.cli;

import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * Consistent terminal output and ASCII table formatting utility for FreshMart CLI.
 * Optional ANSI colours are disabled by default for maximum Windows/IDE compatibility.
 */
public class K2639217_CliFormatter {

    private static final String ANSI_RESET = "\u001B[0m";
    private static final String ANSI_GREEN = "\u001B[32m";
    private static final String ANSI_RED = "\u001B[31m";
    private static final String ANSI_YELLOW = "\u001B[33m";
    private static final String ANSI_CYAN = "\u001B[36m";

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final PrintStream out;
    private final boolean ansiEnabled;

    public K2639217_CliFormatter(PrintStream out) {
        this(out, false);
    }

    public K2639217_CliFormatter(PrintStream out, boolean ansiEnabled) {
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.ansiEnabled = ansiEnabled;
    }

    public void printMainMenu() {
        out.println("========================================");
        out.println("     FRESHMART GROCERY DELIVERY SYSTEM");
        out.println("========================================");
        out.println("[1] Sign In");
        out.println("[2] Customer Registration");
        out.println("[3] Continue as Guest");
        out.println("[0] Exit Application");
        out.println("========================================");
    }

    public void printSectionHeader(String title) {
        out.println();
        out.println("----------------------------------------");
        out.println("  " + title);
        out.println("----------------------------------------");
    }

    public void printNumberedMenu(String title, String zeroLabel, String... items) {
        printSectionHeader(title);
        for (int i = 0; i < items.length; i++) {
            out.println("[" + (i + 1) + "] " + items[i]);
        }
        out.println("[0] " + zeroLabel);
        out.println("----------------------------------------");
    }

    public void printSuccess(String message) {
        out.println(colorize(ANSI_GREEN, "[SUCCESS] " + message));
    }

    public void printError(String message) {
        out.println(colorize(ANSI_RED, "[ERROR] " + message));
    }

    public void printWarning(String message) {
        out.println(colorize(ANSI_YELLOW, "[WARNING] " + message));
    }

    public void printInfo(String message) {
        out.println(colorize(ANSI_CYAN, "[INFO] " + message));
    }

    public void printEmpty(String message) {
        out.println("(No records) " + message);
    }

    public void printTable(String[] headers, List<String[]> rows, String emptyMessage) {
        if (rows == null || rows.isEmpty()) {
            printEmpty(emptyMessage);
            return;
        }
        int cols = headers.length;
        int[] widths = new int[cols];
        for (int c = 0; c < cols; c++) {
            widths[c] = headers[c] != null ? headers[c].length() : 0;
        }
        for (String[] row : rows) {
            for (int c = 0; c < cols && c < row.length; c++) {
                int len = row[c] != null ? row[c].length() : 0;
                if (len > widths[c]) {
                    widths[c] = len;
                }
            }
        }

        StringBuilder sep = new StringBuilder("+");
        for (int w : widths) {
            sep.append("-".repeat(w + 2)).append("+");
        }
        String border = sep.toString();

        out.println(border);
        printRow(headers, widths);
        out.println(border);
        for (String[] row : rows) {
            printRow(row, widths);
        }
        out.println(border);
    }

    private void printRow(String[] row, int[] widths) {
        StringBuilder sb = new StringBuilder("|");
        for (int c = 0; c < widths.length; c++) {
            String cell = (c < row.length && row[c] != null) ? row[c] : "";
            sb.append(" ").append(String.format("%-" + widths[c] + "s", cell)).append(" |");
        }
        out.println(sb);
    }

    public String formatCurrency(BigDecimal amount) {
        BigDecimal safe = amount == null ? BigDecimal.ZERO : amount;
        return "LKR " + safe.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public String formatDate(LocalDate date) {
        return date == null ? "-" : date.format(DATE_FMT);
    }

    public String formatDateTime(LocalDateTime dateTime) {
        return dateTime == null ? "-" : dateTime.format(TS_FMT);
    }

    public String formatStockStatus(String status) {
        return status == null ? "-" : status;
    }

    public String formatOrderStatus(K2639217_OrderStatus status) {
        return status == null ? "-" : status.getDisplayName();
    }

    public String formatPaymentStatus(K2639217_PaymentStatus status) {
        return status == null ? "-" : status.getDisplayName();
    }

    public static String truncate(String text, int maxLen) {
        if (text == null) {
            return "-";
        }
        if (text.length() <= maxLen) {
            return text;
        }
        if (maxLen <= 3) {
            return text.substring(0, Math.max(0, maxLen));
        }
        return text.substring(0, maxLen - 3) + "...";
    }

    private String colorize(String ansi, String text) {
        return ansiEnabled ? ansi + text + ANSI_RESET : text;
    }
}
