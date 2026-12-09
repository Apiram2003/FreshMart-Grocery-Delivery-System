package com.freshmart.repository;

import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

/**
 * Repository for immutable {@code invoices} table persistence and snapshot retrieval.
 * Preserves caller-owned JDBC connections.
 */
public class K2639217_InvoiceRepository {

    private static final DateTimeFormatter CODE_DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private static final String BASE_SELECT =
            "SELECT i.id, i.order_id, o.code AS order_code, i.invoice_number, i.customer_id, "
            + "i.customer_nic, i.customer_name, i.customer_email, i.customer_contact, "
            + "o.delivery_address, o.delivery_date, dts.slot_name AS delivery_slot_name, "
            + "o.status AS order_status, o.payment_status, i.total_product_value, i.total_discount, "
            + "i.total_delivery_fee, i.total_tax, i.final_amount, "
            + "i.issue_timestamp, i.template_version, i.pdf_path, i.create_ts "
            + "FROM invoices i "
            + "INNER JOIN orders o ON i.order_id = o.id "
            + "LEFT JOIN delivery_time_slots dts ON o.delivery_slot_id = dts.id ";

    private static final String FIND_BY_ID = BASE_SELECT + "WHERE i.id = ?";
    private static final String FIND_BY_ORDER_ID = BASE_SELECT + "WHERE i.order_id = ?";
    private static final String FIND_BY_ORDER_CODE = BASE_SELECT + "WHERE UPPER(o.code) = UPPER(?)";
    private static final String FIND_BY_NUMBER = BASE_SELECT + "WHERE UPPER(i.invoice_number) = UPPER(?)";

    private static final String INSERT_INVOICE =
            "INSERT INTO invoices (order_id, invoice_number, customer_id, customer_nic, "
            + "customer_name, customer_email, customer_contact, total_product_value, "
            + "total_discount, total_delivery_fee, total_tax, final_amount, template_version) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_INVOICE_NUMBER =
            "UPDATE invoices SET invoice_number = ? WHERE id = ?";

    private final K2639217_OrderRepository orderRepository;
    private final K2639217_PaymentRepository paymentRepository = new K2639217_PaymentRepository();

    public K2639217_InvoiceRepository() {
        this(new K2639217_OrderRepository());
    }

    public K2639217_InvoiceRepository(K2639217_OrderRepository orderRepository) {
        this.orderRepository = Objects.requireNonNull(orderRepository);
    }

    public void insertInvoice(Connection connection, K2639217_Invoice invoice,
                              LocalDate issueDate) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(invoice, "Invoice must not be null.");
        Objects.requireNonNull(issueDate, "Issue date must not be null.");

        String tempNumber = "TMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_INVOICE, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, invoice.getOrderId());
            stmt.setString(2, tempNumber);
            stmt.setLong(3, invoice.getCustomerId());
            stmt.setString(4, invoice.getCustomerNic());
            stmt.setString(5, invoice.getCustomerName());
            stmt.setString(6, invoice.getCustomerEmail());
            stmt.setString(7, invoice.getCustomerContact());
            stmt.setBigDecimal(8, invoice.getTotalProductValue());
            stmt.setBigDecimal(9, invoice.getTotalDiscount());
            stmt.setBigDecimal(10, invoice.getTotalDeliveryFee());
            stmt.setBigDecimal(11, invoice.getTotalTax());
            stmt.setBigDecimal(12, invoice.getFinalAmount());
            stmt.setString(13, invoice.getTemplateVersion() != null ? invoice.getTemplateVersion() : "v1.0");
            stmt.executeUpdate();

            long generatedId;
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Failed to retrieve generated invoice ID.");
                }
                generatedId = keys.getLong(1);
            }

            String invoiceNumber = String.format("INV-%s-%06d",
                    issueDate.format(CODE_DATE_FORMAT), generatedId);
            try (PreparedStatement numStmt = connection.prepareStatement(UPDATE_INVOICE_NUMBER)) {
                numStmt.setString(1, invoiceNumber);
                numStmt.setLong(2, generatedId);
                numStmt.executeUpdate();
            }

            invoice.setInvoiceId(generatedId);
            invoice.setInvoiceNumber(invoiceNumber);
        }
    }

    public K2639217_Invoice findById(Connection connection, long invoiceId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID)) {
            stmt.setLong(1, invoiceId);
            return executeSingleQuery(connection, stmt);
        }
    }

    public K2639217_Invoice findByOrderId(Connection connection, long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ORDER_ID)) {
            stmt.setLong(1, orderId);
            return executeSingleQuery(connection, stmt);
        }
    }

    public K2639217_Invoice findByInvoiceNumber(Connection connection, String invoiceNumber) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (invoiceNumber == null || invoiceNumber.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_NUMBER)) {
            stmt.setString(1, invoiceNumber.trim());
            return executeSingleQuery(connection, stmt);
        }
    }

    public K2639217_Invoice findByOrderCode(Connection connection, String orderCode) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (orderCode == null || orderCode.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ORDER_CODE)) {
            stmt.setString(1, orderCode.trim());
            return executeSingleQuery(connection, stmt);
        }
    }

    private K2639217_Invoice executeSingleQuery(Connection connection,
                                                PreparedStatement stmt) throws SQLException {
        try (ResultSet rs = stmt.executeQuery()) {
            if (!rs.next()) {
                return null;
            }
            K2639217_Invoice invoice = mapRow(rs);
            invoice.setItems(orderRepository.findOrderItems(connection, invoice.getOrderId()));
            invoice.setCategorySummaries(orderRepository.findOrderCategorySummaries(connection, invoice.getOrderId()));
            invoice.setCancellation(orderRepository.findCancellationByOrderId(connection, invoice.getOrderId()));
            invoice.setPayment(paymentRepository.findByOrderId(connection, invoice.getOrderId()));
            return invoice;
        }
    }

    private K2639217_Invoice mapRow(ResultSet rs) throws SQLException {
        K2639217_Invoice invoice = new K2639217_Invoice();
        invoice.setInvoiceId(rs.getLong("id"));
        invoice.setOrderId(rs.getLong("order_id"));
        invoice.setOrderCode(rs.getString("order_code"));
        invoice.setInvoiceNumber(rs.getString("invoice_number"));
        invoice.setCustomerId(rs.getLong("customer_id"));
        invoice.setCustomerNic(rs.getString("customer_nic"));
        invoice.setCustomerName(rs.getString("customer_name"));
        invoice.setCustomerEmail(rs.getString("customer_email"));
        invoice.setCustomerContact(rs.getString("customer_contact"));
        invoice.setDeliveryAddress(rs.getString("delivery_address"));
        Date delivDate = rs.getDate("delivery_date");
        if (delivDate != null) {
            invoice.setDeliveryDate(delivDate.toLocalDate());
        }
        invoice.setDeliverySlotName(rs.getString("delivery_slot_name"));
        invoice.setOrderStatus(K2639217_OrderStatus.fromDbValue(rs.getString("order_status")));
        invoice.setPaymentStatus(K2639217_PaymentStatus.fromDbValue(rs.getString("payment_status")));
        invoice.setTotalProductValue(rs.getBigDecimal("total_product_value"));
        invoice.setTotalDiscount(rs.getBigDecimal("total_discount"));
        invoice.setTotalDeliveryFee(rs.getBigDecimal("total_delivery_fee"));
        invoice.setTotalTax(rs.getBigDecimal("total_tax"));
        invoice.setFinalAmount(rs.getBigDecimal("final_amount"));
        Timestamp issueTs = rs.getTimestamp("issue_timestamp");
        if (issueTs != null) {
            invoice.setIssueTimestamp(issueTs.toLocalDateTime());
        }
        invoice.setTemplateVersion(rs.getString("template_version"));
        invoice.setPdfPath(rs.getString("pdf_path"));
        Timestamp createTs = rs.getTimestamp("create_ts");
        if (createTs != null) {
            invoice.setCreatedAt(createTs.toLocalDateTime());
        }
        return invoice;
    }
}
