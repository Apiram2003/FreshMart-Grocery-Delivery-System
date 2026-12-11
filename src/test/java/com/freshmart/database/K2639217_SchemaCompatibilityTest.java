package com.freshmart.database;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Prevents future schema drift between database/01_schema.sql and repository requirements.
 * Also supports optional live verification against an explicitly configured isolated test database
 * via -Dfreshmart.schema.test.config=... without ever modifying freshmart_db.
 */
@DisplayName("Schema Compatibility Verification")
class K2639217_SchemaCompatibilityTest {

    private static final Map<String, List<String>> REQUIRED_TABLE_COLUMNS = buildRequiredColumns();

    private static Map<String, List<String>> buildRequiredColumns() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("users", List.of("id", "username", "email", "password_hash", "role", "create_ts", "update_ts"));
        map.put("customers", List.of("id", "user_id", "nic", "full_name", "contact_number", "default_delivery_address", "create_ts", "update_ts"));
        map.put("categories", List.of("id", "name", "prefix", "description", "minimum_order", "delivery_fee", "discount_rate", "tax_rate"));
        map.put("products", List.of("id", "category_id", "code", "name", "unit_price", "stock_quantity", "stock_status", "low_stock_threshold", "manual_stock_status_override", "soft_delete", "unit_of_measurement"));
        map.put("delivery_time_slots", List.of("id", "slot_name", "start_time", "end_time", "is_active"));
        map.put("carts", List.of("id", "customer_id", "create_ts", "update_ts"));
        map.put("cart_items", List.of("id", "cart_id", "product_id", "quantity", "unit_price"));
        map.put("orders", List.of("id", "code", "checkout_token", "customer_id", "customer_nic", "customer_name", "customer_email", "customer_contact", "delivery_address", "delivery_date", "delivery_slot_id", "status", "payment_status", "total_product_value", "total_discount", "total_delivery_fee", "total_tax", "final_payable", "order_date"));
        map.put("order_items", List.of("id", "order_id", "product_id", "product_code", "product_name", "category_id", "unit_price", "quantity", "unit_of_measurement", "discount", "subtotal"));
        map.put("order_category_summaries", List.of("id", "order_id", "category_id", "subtotal", "discount", "discounted_subtotal", "delivery_fee", "tax_rate", "tax_amount", "payable_amount"));
        map.put("invoices", List.of("id", "order_id", "invoice_number", "customer_id", "customer_nic", "customer_name", "customer_email", "customer_contact", "total_product_value", "total_discount", "total_delivery_fee", "total_tax", "final_amount", "issue_timestamp", "template_version", "pdf_path"));
        map.put("order_cancellations", List.of("id", "order_id", "reason_code", "notes", "responsible_user", "stock_restored"));
        map.put("order_status_history", List.of("id", "order_id", "from_status", "to_status", "changed_by", "notes", "create_ts"));
        map.put("stock_movements", List.of("id", "product_id", "type", "quantity", "previous_quantity", "new_quantity", "reason", "related_order_id", "responsible_user_id", "responsible_user"));
        map.put("payments", List.of("id", "order_id", "amount", "method", "paid_at", "confirmed_by", "notes"));
        map.put("customer_notifications", List.of("id", "customer_id", "order_id", "order_code", "previous_status", "new_status", "transition_key", "message", "is_read", "read_ts", "create_ts"));
        return map;
    }

    @Test
    @DisplayName("database/01_schema.sql defines all 16 tables and application-required columns safely")
    void testInstallationSchemaMatchesRepositoryRequirements() throws IOException {
        String sql = Files.readString(Path.of("database", "01_schema.sql"), StandardCharsets.UTF_8);

        assertFalse(Pattern.compile("(?im)^\\s*USE\\s+").matcher(sql).find(),
                "Schema script must not hardcode a USE database statement");
        assertFalse(sql.toLowerCase().contains("freshmart_db."), "Schema script must not reference freshmart_db directly");
        assertFalse(sql.toLowerCase().contains("drop table"), "Schema script must not contain destructive DROP statements");

        for (Map.Entry<String, List<String>> entry : REQUIRED_TABLE_COLUMNS.entrySet()) {
            String table = entry.getKey();
            String block = extractCreateTableBlock(sql, table);
            assertNotNull(block, "Missing CREATE TABLE block for " + table);
            for (String col : entry.getValue()) {
                assertTrue(
                        Pattern.compile("(?m)^\\s+" + Pattern.quote(col) + "\\s+").matcher(block).find(),
                        "Missing required column '" + col + "' in table '" + table + "'");
            }
        }

        String historyBlock = extractCreateTableBlock(sql, "order_status_history");
        assertNotNull(historyBlock);
        assertTrue(historyBlock.contains("from_status") && historyBlock.contains("DEFAULT NULL"),
                "order_status_history.from_status must allow NULL for initial CONFIRMED status entry");

        String notifBlock = extractCreateTableBlock(sql, "customer_notifications");
        assertNotNull(notifBlock);
        assertTrue(notifBlock.contains("transition_key VARCHAR(64) NOT NULL"),
                "customer_notifications.transition_key must be NOT NULL for deduplication");
        assertTrue(notifBlock.contains("uq_notif_order_transition (order_id, transition_key)"),
                "customer_notifications must enforce unique (order_id, transition_key)");
    }

    @Test
    @DisplayName("Optional live schema check against explicitly configured isolated test database")
    void testExplicitIsolatedDatabaseSchemaIfConfigured() throws SQLException {
        String isolatedConfig = System.getProperty("freshmart.schema.test.config");
        if (isolatedConfig == null || isolatedConfig.isBlank()) {
            return;
        }
        String previous = System.getProperty("freshmart.db.config");
        System.setProperty("freshmart.db.config", isolatedConfig);
        try {
            K2639217_DatabaseConfig cfg = new K2639217_DatabaseConfig();
            cfg.load();
            K2639217_DatabaseConnection connFactory = new K2639217_DatabaseConnection(cfg);
            try (Connection conn = connFactory.getConnection()) {
                String dbName = conn.getCatalog();
                assertNotEquals("freshmart_db", dbName, "Schema test config must never target freshmart_db");

                for (Map.Entry<String, List<String>> entry : REQUIRED_TABLE_COLUMNS.entrySet()) {
                    String table = entry.getKey();
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT COLUMN_NAME FROM information_schema.columns "
                            + "WHERE table_schema = ? AND table_name = ?")) {
                        ps.setString(1, dbName);
                        ps.setString(2, table);
                        List<String> actualCols = new java.util.ArrayList<>();
                        try (ResultSet rs = ps.executeQuery()) {
                            while (rs.next()) {
                                actualCols.add(rs.getString(1));
                            }
                        }
                        for (String required : entry.getValue()) {
                            assertTrue(actualCols.contains(required),
                                    "Isolated DB '" + dbName + "' missing " + table + "." + required);
                        }
                    }
                }
            }
        } finally {
            if (previous == null) {
                System.clearProperty("freshmart.db.config");
            } else {
                System.setProperty("freshmart.db.config", previous);
            }
        }
    }

    private static String extractCreateTableBlock(String sql, String tableName) {
        Pattern p = Pattern.compile(
                "CREATE TABLE IF NOT EXISTS\\s+" + Pattern.quote(tableName) + "\\s*\\((.*?)\\)\\s*ENGINE=InnoDB",
                Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(sql);
        return m.find() ? m.group(1) : null;
    }
}
