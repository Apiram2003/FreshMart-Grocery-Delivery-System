package com.freshmart.cli;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;

/**
 * Reusable terminal input and validation utility for the FreshMart CLI application.
 * Uses a single BufferedReader over an injectable InputStream for deterministic testing
 * and iterative menu navigation without call-stack recursion.
 */
public class K2639217_CliInput {

    /** Thrown when the input stream reaches EOF unexpectedly. */
    public static class EndOfInputException extends RuntimeException {
        public EndOfInputException(String message) {
            super(message);
        }
    }

    /** Thrown when the user enters a back navigation command (0, b, or back). */
    public static class BackNavigationException extends RuntimeException {
        public BackNavigationException() {
            super("Returning to previous menu.");
        }
    }

    private final BufferedReader reader;
    private final PrintStream out;
    private final boolean allowSystemConsole;

    public K2639217_CliInput(InputStream in, PrintStream out) {
        this(in, out, false);
    }

    public K2639217_CliInput(InputStream in, PrintStream out, boolean allowSystemConsole) {
        Objects.requireNonNull(in, "InputStream must not be null.");
        Objects.requireNonNull(out, "PrintStream must not be null.");
        this.reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        this.out = out;
        this.allowSystemConsole = allowSystemConsole;
    }

    public String readRawLine(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            String line = reader.readLine();
            if (line == null) {
                throw new EndOfInputException("End of input stream reached.");
            }
            return line;
        } catch (IOException ex) {
            throw new EndOfInputException("Failed to read terminal input: " + ex.getMessage());
        }
    }

    public int readMenuChoice(String prompt, int min, int max) {
        while (true) {
            String raw = readRawLine(prompt).trim();
            try {
                int choice = Integer.parseInt(raw);
                if (choice >= min && choice <= max) {
                    return choice;
                }
                out.println("[ERROR] Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException ex) {
                out.println("[ERROR] Invalid choice. Please enter a valid menu number.");
            }
        }
    }

    public String readRequiredText(String prompt, int minLength, int maxLength) {
        while (true) {
            String raw = readRawLine(prompt).trim();
            checkBack(raw);
            if (raw.length() < minLength || raw.length() > maxLength) {
                out.println("[ERROR] Input must be between " + minLength + " and " + maxLength + " characters.");
                continue;
            }
            return raw;
        }
    }

    public String readOptionalText(String prompt, int maxLength) {
        while (true) {
            String raw = readRawLine(prompt).trim();
            if ("b".equalsIgnoreCase(raw) || "back".equalsIgnoreCase(raw)) {
                throw new BackNavigationException();
            }
            if (raw.length() > maxLength) {
                out.println("[ERROR] Input must not exceed " + maxLength + " characters.");
                continue;
            }
            return raw;
        }
    }

    public int readInt(String prompt, int min, int max) {
        while (true) {
            String raw = readRawLine(prompt).trim();
            checkBack(raw);
            try {
                int val = Integer.parseInt(raw);
                if (val < min || val > max) {
                    out.println("[ERROR] Value must be between " + min + " and " + max + ".");
                    continue;
                }
                return val;
            } catch (NumberFormatException ex) {
                out.println("[ERROR] Please enter a valid whole number.");
            }
        }
    }

    public int readPositiveInt(String prompt) {
        return readInt(prompt, 1, Integer.MAX_VALUE);
    }

    public BigDecimal readMonetaryAmount(String prompt, boolean allowZero) {
        while (true) {
            String raw = readRawLine(prompt).trim();
            checkBack(raw);
            try {
                BigDecimal val = new BigDecimal(raw);
                if (val.scale() > 2) {
                    out.println("[ERROR] Amount must have at most 2 decimal places.");
                    continue;
                }
                if (allowZero ? val.compareTo(BigDecimal.ZERO) < 0 : val.compareTo(BigDecimal.ZERO) <= 0) {
                    out.println(allowZero
                            ? "[ERROR] Amount cannot be negative."
                            : "[ERROR] Amount must be greater than 0.00.");
                    continue;
                }
                return val.setScale(2, RoundingMode.HALF_UP);
            } catch (NumberFormatException ex) {
                out.println("[ERROR] Please enter a valid decimal amount (e.g. 250.00).");
            }
        }
    }

    public LocalDate readDate(String prompt) {
        while (true) {
            String raw = readRawLine(prompt).trim();
            checkBack(raw);
            try {
                return LocalDate.parse(raw);
            } catch (DateTimeParseException ex) {
                out.println("[ERROR] Invalid date format. Please use YYYY-MM-DD (e.g. 2026-12-10).");
            }
        }
    }

    public boolean readConfirmation(String prompt) {
        while (true) {
            String raw = readRawLine(prompt + " (y/n): ").trim().toLowerCase();
            if ("y".equals(raw) || "yes".equals(raw)) {
                return true;
            }
            if ("n".equals(raw) || "no".equals(raw)) {
                return false;
            }
            out.println("[ERROR] Please enter 'y' for yes or 'n' for no.");
        }
    }

    public String readPassword(String prompt) {
        if (allowSystemConsole) {
            Console console = System.console();
            if (console != null) {
                char[] chars = console.readPassword("%s", prompt);
                if (chars == null) {
                    throw new EndOfInputException("End of password input.");
                }
                String value = new String(chars);
                java.util.Arrays.fill(chars, '\0');
                return value;
            }
            out.println("[WARNING] Masked password input is unavailable in this terminal; your input will be visible.");
            if (!readConfirmation("Continue with visible password input?")) {
                throw new BackNavigationException();
            }
        }
        return readRawLine(prompt);
    }

    private void checkBack(String raw) {
        if ("b".equalsIgnoreCase(raw) || "back".equalsIgnoreCase(raw)) {
            throw new BackNavigationException();
        }
    }
}
