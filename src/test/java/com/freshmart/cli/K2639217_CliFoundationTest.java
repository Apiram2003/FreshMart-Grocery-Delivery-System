package com.freshmart.cli;

import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CLI01 Terminal Input, Formatter & Main Menu Foundation Tests")
class K2639217_CliFoundationTest {

    private K2639217_CliInput inputOf(String data, ByteArrayOutputStream outBuf) {
        return new K2639217_CliInput(
                new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(outBuf, true, StandardCharsets.UTF_8),
                false
        );
    }

    @Test
    @DisplayName("Valid and invalid menu choices recover cleanly")
    void testMenuChoiceValidation() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        K2639217_CliInput input = inputOf("abc\n9\n-1\n2\n", out);
        int choice = input.readMenuChoice("Choice: ", 0, 3);
        assertEquals(2, choice);
        String printed = out.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("Invalid choice"));
        assertTrue(printed.contains("between 0 and 3"));
    }

    @Test
    @DisplayName("Integer and positive quantity validation")
    void testIntegerValidation() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        K2639217_CliInput input = inputOf("xyz\n0\n-5\n12\n", out);
        int qty = input.readPositiveInt("Qty: ");
        assertEquals(12, qty);
    }

    @Test
    @DisplayName("Monetary input validation rejects negative, zero, and >2 decimals")
    void testMonetaryValidation() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        K2639217_CliInput input = inputOf("abc\n-10.00\n0.00\n12.345\n250.5\n", out);
        BigDecimal amount = input.readMonetaryAmount("Amount: ", false);
        assertEquals(new BigDecimal("250.50"), amount);
    }

    @Test
    @DisplayName("Date input validation rejects malformed dates and parses ISO dates")
    void testDateValidation() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        K2639217_CliInput input = inputOf("12/10/2026\n2026-13-01\n2026-12-10\n", out);
        LocalDate date = input.readDate("Date: ");
        assertEquals(LocalDate.of(2026, 12, 10), date);
    }

    @Test
    @DisplayName("Yes/No confirmation and back navigation handling")
    void testConfirmationAndBackNavigation() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        K2639217_CliInput input = inputOf("maybe\ny\nn\nback\n", out);
        assertTrue(input.readConfirmation("Proceed"));
        assertFalse(input.readConfirmation("Proceed"));
        assertThrows(K2639217_CliInput.BackNavigationException.class,
                () -> input.readRequiredText("Name: ", 2, 50));
    }

    @Test
    @DisplayName("End-of-input throws EndOfInputException and CliApplication exits gracefully")
    void testEndOfInputAndGracefulExit() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        K2639217_CliInput eofInput = inputOf("", out);
        assertThrows(K2639217_CliInput.EndOfInputException.class,
                () -> eofInput.readMenuChoice("Choice: ", 0, 3));

        ByteArrayOutputStream appOut = new ByteArrayOutputStream();
        K2639217_CliApplication app = new K2639217_CliApplication(
                new ByteArrayInputStream("9\n1\nb\n0\n".getBytes(StandardCharsets.UTF_8)),
                new PrintStream(appOut, true, StandardCharsets.UTF_8),
                false
        );
        app.run();
        String output = appOut.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("FRESHMART GROCERY DELIVERY SYSTEM"));
        assertTrue(output.contains("[1] Sign In"));
        assertTrue(output.contains("[0] Exit Application"));
        assertTrue(output.contains("Goodbye!"));

        // Empty EOF stream also exits cleanly without infinite loop
        ByteArrayOutputStream eofAppOut = new ByteArrayOutputStream();
        new K2639217_CliApplication(
                new ByteArrayInputStream(new byte[0]),
                new PrintStream(eofAppOut, true, StandardCharsets.UTF_8),
                false
        ).run();
        assertTrue(eofAppOut.toString(StandardCharsets.UTF_8).contains("Input stream ended"));
    }

    @Test
    @DisplayName("Terminal table, status, and currency formatting")
    void testFormatterOutput() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(
                new PrintStream(out, true, StandardCharsets.UTF_8), false);

        fmt.printTable(new String[]{"Code", "Name"}, Collections.emptyList(), "No products.");
        fmt.printTable(new String[]{"Code", "Name", "Price"},
                Collections.singletonList(new String[]{"VEG-0001", "Carrots", fmt.formatCurrency(new BigDecimal("250.5"))}),
                "Empty");
        assertEquals("Confirmed", fmt.formatOrderStatus(K2639217_OrderStatus.CONFIRMED));
        assertEquals("Unpaid", fmt.formatPaymentStatus(K2639217_PaymentStatus.UNPAID));

        String printed = out.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("(No records) No products."));
        assertTrue(printed.contains("| VEG-0001 | Carrots | LKR 250.50 |"));
    }

    @Test
    @DisplayName("Formatter truncate handles null, empty, short, exact, long, and small maxLen inputs")
    void testFormatterTruncate() {
        assertEquals("-", K2639217_CliFormatter.truncate(null, 10));
        assertEquals("", K2639217_CliFormatter.truncate("", 10));
        assertEquals("Tea", K2639217_CliFormatter.truncate("Tea", 10));
        assertEquals("Fresh", K2639217_CliFormatter.truncate("Fresh", 5));
        assertEquals("Fresh O...", K2639217_CliFormatter.truncate("Fresh Organic Carrots", 10));
        assertEquals("Fre", K2639217_CliFormatter.truncate("Fresh", 3));
        assertEquals("", K2639217_CliFormatter.truncate("Fresh", 0));
    }
}
