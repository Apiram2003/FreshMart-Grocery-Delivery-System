package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Service layer for Invoice retrieval, role-based authorization,
 * A4 PDF generation via Apache PDFBox, and printing (M10).
 * Invoices are immutable snapshots and cannot be edited or deleted.
 */
public class K2639217_InvoiceService {

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final Color FRESHMART_GREEN = new Color(0x16, 0x80, 0x4B);
    private static final Color LIGHT_BG = new Color(0xF3, 0xF4, 0xF6);

    private final K2639217_InvoiceRepository invoiceRepository;
    private final K2639217_SessionManager sessionManager;
    private final ConnectionSupplier connectionSupplier;

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection open() throws SQLException;
    }

    public K2639217_InvoiceService() {
        this(new K2639217_InvoiceRepository(),
                K2639217_SessionManager.getInstance(),
                () -> {
                    K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
                    config.load();
                    return new K2639217_DatabaseConnection(config).getConnection();
                });
    }

    public K2639217_InvoiceService(K2639217_InvoiceRepository invoiceRepository,
                                   K2639217_SessionManager sessionManager,
                                   ConnectionSupplier connectionSupplier) {
        this.invoiceRepository = Objects.requireNonNull(invoiceRepository);
        this.sessionManager = Objects.requireNonNull(sessionManager);
        this.connectionSupplier = Objects.requireNonNull(connectionSupplier);
    }

    public K2639217_Invoice getInvoiceByOrderId(long orderId) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getInvoiceByOrderId(connection, orderId);
        }
    }

    public K2639217_Invoice getInvoiceByOrderId(Connection connection, long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireAuthenticatedViewer();
        K2639217_Invoice invoice = invoiceRepository.findByOrderId(connection, orderId);
        if (invoice != null) {
            enforceOwnership(invoice);
        }
        return invoice;
    }

    public K2639217_Invoice getInvoiceByNumber(String invoiceNumber) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getInvoiceByNumber(connection, invoiceNumber);
        }
    }

    public K2639217_Invoice getInvoiceByNumber(Connection connection, String invoiceNumber) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireAuthenticatedViewer();
        K2639217_Invoice invoice = invoiceRepository.findByInvoiceNumber(connection, invoiceNumber);
        if (invoice != null) {
            enforceOwnership(invoice);
        }
        return invoice;
    }

    public K2639217_Invoice getInvoiceByOrderCode(String orderCode) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getInvoiceByOrderCode(connection, orderCode);
        }
    }

    public K2639217_Invoice getInvoiceByOrderCode(Connection connection, String orderCode) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireAuthenticatedViewer();
        K2639217_Invoice invoice = invoiceRepository.findByOrderCode(connection, orderCode);
        if (invoice != null) {
            enforceOwnership(invoice);
        }
        return invoice;
    }

    public void exportInvoiceToPdf(K2639217_Invoice invoice, File outputFile) throws IOException {
        Objects.requireNonNull(invoice, "Invoice must not be null.");
        Objects.requireNonNull(outputFile, "Output file must not be null.");
        enforceOwnership(invoice);
        try (PDDocument document = buildPdfDocument(invoice)) {
            document.save(outputFile);
        }
    }

    public byte[] createInvoicePdfBytes(K2639217_Invoice invoice) throws IOException {
        Objects.requireNonNull(invoice, "Invoice must not be null.");
        enforceOwnership(invoice);
        try (PDDocument document = buildPdfDocument(invoice);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.save(out);
            return out.toByteArray();
        }
    }

    private PDDocument buildPdfDocument(K2639217_Invoice invoice) throws IOException {
        PDDocument doc = new PDDocument();
        PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

        float margin = 45f;
        float pageWidth = PDRectangle.A4.getWidth();
        float pageHeight = PDRectangle.A4.getHeight();
        float contentWidth = pageWidth - (2 * margin);
        float bottomLimit = 60f;

        PDPage page = new PDPage(PDRectangle.A4);
        doc.addPage(page);
        PDPageContentStream cs = new PDPageContentStream(doc, page);
        float y = pageHeight - margin;

        // Brand Header Banner
        cs.setNonStrokingColor(FRESHMART_GREEN);
        cs.addRect(margin, y - 48, contentWidth, 48);
        cs.fill();

        cs.setNonStrokingColor(Color.WHITE);
        drawText(cs, bold, 16, margin + 12, y - 22, "FreshMart Grocery Delivery System");
        drawText(cs, regular, 10, margin + 12, y - 38, "Grocery Delivery Invoice (Cash on Delivery)");
        drawText(cs, bold, 11, pageWidth - margin - 175, y - 28,
                "Invoice: " + safe(invoice.getInvoiceNumber()));

        y -= 68;
        cs.setNonStrokingColor(Color.BLACK);

        // Order & Customer Metadata
        drawText(cs, bold, 10, margin, y, "Order Number: " + safe(invoice.getOrderCode()));
        drawText(cs, regular, 10, margin + 260, y,
                "Issued: " + (invoice.getIssueTimestamp() != null
                        ? invoice.getIssueTimestamp().format(TS_FORMAT) : "N/A"));
        y -= 15;

        drawText(cs, regular, 10, margin, y,
                "Customer: " + safe(invoice.getCustomerName()) + " (ID: " + invoice.getCustomerId() + ")");
        drawText(cs, regular, 10, margin + 260, y, "NIC: " + safe(invoice.getCustomerNic()));
        y -= 15;

        drawText(cs, regular, 10, margin, y, "Email: " + safe(invoice.getCustomerEmail()));
        drawText(cs, regular, 10, margin + 260, y, "Contact: " + safe(invoice.getCustomerContact()));
        y -= 15;

        drawText(cs, regular, 10, margin, y,
                "Delivery Date: " + (invoice.getDeliveryDate() != null
                        ? invoice.getDeliveryDate().format(DATE_FORMAT) : "N/A")
                + " | Slot: " + safe(K2639217_DeliveryTimeSlot.formatSlotLabel(invoice.getDeliverySlotName())));
        y -= 15;

        drawText(cs, bold, 10, margin, y,
                "Order Status: " + invoice.getOrderStatus().getDisplayName());
        drawText(cs, bold, 10, margin + 260, y,
                "Payment: " + invoice.getPaymentMethod() + " (" + invoice.getPaymentStatus().getDisplayName() + ")");
        y -= 15;

        List<String> addressLines = wrapText("Delivery Address: " + safe(invoice.getDeliveryAddress()),
                regular, 10, contentWidth);
        for (String line : addressLines) {
            drawText(cs, regular, 10, margin, y, line);
            y -= 14;
        }
        y -= 8;

        // Product Table Header
        y = drawItemsTableHeader(cs, bold, margin, contentWidth, y);

        for (K2639217_OrderItem item : invoice.getItems()) {
            List<String> nameLines = wrapText(safe(item.getProductName()), regular, 9, 175);
            float rowHeight = Math.max(16, nameLines.size() * 12 + 4);

            if (y - rowHeight < bottomLimit) {
                cs.close();
                page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                cs = new PDPageContentStream(doc, page);
                y = pageHeight - margin;
                y = drawItemsTableHeader(cs, bold, margin, contentWidth, y);
            }

            cs.setNonStrokingColor(Color.BLACK);
            drawText(cs, regular, 9, margin + 4, y - 11, safe(item.getProductCode()));
            float nameY = y - 11;
            for (String nLine : nameLines) {
                drawText(cs, regular, 9, margin + 72, nameY, nLine);
                nameY -= 11;
            }
            drawText(cs, regular, 9, margin + 255, y - 11, safe(item.getCategoryName()));
            drawRightAlignedText(cs, regular, 9, margin + 395, y - 11, formatMoney(item.getUnitPrice()));
            drawRightAlignedText(cs, regular, 9, margin + 435, y - 11, String.valueOf(item.getQuantity()));
            drawRightAlignedText(cs, regular, 9, margin + contentWidth - 6, y - 11, formatMoney(item.getSubtotal()));
            y -= rowHeight;
        }

        y -= 12;

        // Category Breakdown & Billing Summary
        if (y - 160 < bottomLimit) {
            cs.close();
            page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            cs = new PDPageContentStream(doc, page);
            y = pageHeight - margin;
        }

        if (!invoice.getCategorySummaries().isEmpty()) {
            drawText(cs, bold, 10, margin, y, "Category Billing Breakdown (LKR)");
            y -= 14;
            for (K2639217_OrderCategorySummary cat : invoice.getCategorySummaries()) {
                if (y - 16 < bottomLimit) {
                    cs.close();
                    page = new PDPage(PDRectangle.A4);
                    doc.addPage(page);
                    cs = new PDPageContentStream(doc, page);
                    y = pageHeight - margin;
                }
                String line = String.format("%s | Subtotal: %s | Disc: %s | Delivery: %s | Tax (%s%%): %s | Payable: %s",
                        safe(cat.getCategoryName()),
                        formatMoney(cat.getSubtotal()),
                        formatMoney(cat.getDiscount()),
                        formatMoney(cat.getDeliveryFee()),
                        cat.getTaxRate().toPlainString(),
                        formatMoney(cat.getTaxAmount()),
                        formatMoney(cat.getPayableAmount()));
                drawText(cs, regular, 8.5f, margin + 6, y, line);
                y -= 13;
            }
            y -= 8;
        }

        // Totals Box
        if (y - 105 < bottomLimit) {
            cs.close();
            page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            cs = new PDPageContentStream(doc, page);
            y = pageHeight - margin;
        }

        cs.setNonStrokingColor(LIGHT_BG);
        cs.addRect(margin + 230, y - 112, contentWidth - 230, 112);
        cs.fill();

        cs.setNonStrokingColor(Color.BLACK);
        float tx = margin + 242;
        float vxRight = margin + contentWidth - 10;
        drawText(cs, regular, 9.5f, tx, y - 16, "Product Subtotal:");
        drawRightAlignedText(cs, regular, 9.5f, vxRight, y - 16, "LKR " + formatMoney(invoice.getTotalProductValue()));

        drawText(cs, regular, 9.5f, tx, y - 31, "Discount Applied:");
        drawRightAlignedText(cs, regular, 9.5f, vxRight, y - 31, "-LKR " + formatMoney(invoice.getTotalDiscount()));

        drawText(cs, regular, 9.5f, tx, y - 46, "Discounted Subtotal:");
        drawRightAlignedText(cs, regular, 9.5f, vxRight, y - 46, "LKR " + formatMoney(invoice.getDiscountedProductSubtotal()));

        drawText(cs, regular, 9.5f, tx, y - 61, "Delivery Fees:");
        drawRightAlignedText(cs, regular, 9.5f, vxRight, y - 61, "LKR " + formatMoney(invoice.getTotalDeliveryFee()));

        drawText(cs, regular, 9.5f, tx, y - 76, "Total Tax:");
        drawRightAlignedText(cs, regular, 9.5f, vxRight, y - 76, "LKR " + formatMoney(invoice.getTotalTax()));

        cs.setNonStrokingColor(FRESHMART_GREEN);
        drawText(cs, bold, 10.5f, tx, y - 91, "Original Invoice Total:");
        drawRightAlignedText(cs, bold, 10.5f, vxRight, y - 91, "LKR " + formatMoney(invoice.getFinalAmount()));

        cs.setNonStrokingColor(Color.BLACK);
        drawText(cs, bold, 9.5f, tx, y - 106, "Outstanding Balance:");
        drawRightAlignedText(cs, bold, 9.5f, vxRight, y - 106, "LKR " + formatMoney(invoice.getOutstandingAmount()));

        cs.close();

        // Add Page Numbers across all generated pages
        int totalPages = doc.getNumberOfPages();
        for (int i = 0; i < totalPages; i++) {
            PDPage p = doc.getPage(i);
            try (PDPageContentStream footer = new PDPageContentStream(
                    doc, p, PDPageContentStream.AppendMode.APPEND, true, true)) {
                footer.setNonStrokingColor(Color.DARK_GRAY);
                drawText(footer, regular, 8.5f, pageWidth / 2f - 28, 30,
                        "Page " + (i + 1) + " of " + totalPages);
            }
        }
        return doc;
    }

    private float drawItemsTableHeader(PDPageContentStream cs, PDFont bold,
                                       float margin, float contentWidth, float y) throws IOException {
        cs.setNonStrokingColor(FRESHMART_GREEN);
        cs.addRect(margin, y - 18, contentWidth, 18);
        cs.fill();
        cs.setNonStrokingColor(Color.WHITE);
        drawText(cs, bold, 9, margin + 4, y - 13, "Code");
        drawText(cs, bold, 9, margin + 72, y - 13, "Product Name");
        drawText(cs, bold, 9, margin + 255, y - 13, "Category");
        drawRightAlignedText(cs, bold, 9, margin + 395, y - 13, "Price");
        drawRightAlignedText(cs, bold, 9, margin + 435, y - 13, "Qty");
        drawRightAlignedText(cs, bold, 9, margin + contentWidth - 6, y - 13, "Subtotal");
        return y - 20;
    }

    private void drawRightAlignedText(PDPageContentStream cs, PDFont font, float size,
                                      float rightX, float y, String text) throws IOException {
        String clean = sanitizeWinAnsi(text);
        float textWidth = font.getStringWidth(clean) / 1000f * size;
        drawText(cs, font, size, rightX - textWidth, y, clean);
    }

    static String formatMoney(BigDecimal amount) {
        BigDecimal safe = amount == null ? BigDecimal.ZERO : amount;
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return df.format(safe);
    }

    private void drawText(PDPageContentStream cs, PDFont font, float size,
                          float x, float y, String text) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(sanitizeWinAnsi(text));
        cs.endText();
    }

    private List<String> wrapText(String text, PDFont font, float fontSize, float maxWidth) throws IOException {
        String clean = sanitizeWinAnsi(text);
        List<String> lines = new ArrayList<>();
        String[] words = clean.split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            String candidate = current.length() == 0 ? word : current + " " + word;
            float width = font.getStringWidth(candidate) / 1000f * fontSize;
            if (width > maxWidth && current.length() > 0) {
                lines.add(current.toString());
                current = new StringBuilder(word);
            } else {
                current = new StringBuilder(candidate);
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    private String sanitizeWinAnsi(String input) {
        if (input == null) {
            return "";
        }
        String normalized = input
                .replace("\u00D4\u00C7\u00F4", "-")
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace('\u2018', '\'')
                .replace('\u2019', '\'')
                .replace('\u201C', '"')
                .replace('\u201D', '"');
        StringBuilder sb = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (ch >= 32 && ch <= 255) {
                sb.append(ch);
            } else if (ch == '\t' || ch == '\n' || ch == '\r') {
                sb.append(' ');
            } else {
                sb.append('?');
            }
        }
        return sb.toString();
    }

    private String safe(String val) {
        return val == null ? "" : val;
    }

    private void requireAuthenticatedViewer() {
        if (!sessionManager.isAdministrator() && !sessionManager.isCustomer()) {
            throw new SecurityException("Only authenticated customers or administrators may access invoices.");
        }
    }

    private void enforceOwnership(K2639217_Invoice invoice) {
        requireAuthenticatedViewer();
        if (sessionManager.isCustomer() && invoice.getCustomerId() != sessionManager.getCustomerId()) {
            throw new SecurityException("Access denied: you may only access your own invoices.");
        }
    }
}
