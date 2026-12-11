package com.freshmart.cli;

import com.freshmart.model.K2639217_Notification;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.repository.K2639217_NotificationRepository;
import com.freshmart.service.K2639217_NotificationService;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M04.4 Customer CLI Notification Handler Tests")
class K2639217_CliNotificationHandlerTest {

    private Connection dummyConnection() {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> null);
    }

    @Test
    @DisplayName("Test 01 - Empty notification screen, invalid menu choice, and back navigation")
    void testEmptyNotificationListAndInvalidInput() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsCustomer(42L);

        K2639217_NotificationService stubService = new K2639217_NotificationService(
                new K2639217_NotificationRepository(), session, this::dummyConnection) {
            @Override
            public List<K2639217_Notification> getCustomerNotifications() {
                return List.of();
            }

            @Override
            public int getUnreadCount() {
                return 0;
            }
        };

        String simulatedInput = "9\n0\n";
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(baos, true, StandardCharsets.UTF_8);
        K2639217_CliInput input = new K2639217_CliInput(
                new ByteArrayInputStream(simulatedInput.getBytes(StandardCharsets.UTF_8)), out, false);
        K2639217_CliNotificationHandler handler = new K2639217_CliNotificationHandler(
                input, new K2639217_CliFormatter(out, false), out, stubService, session);

        handler.runMenu();

        String output = baos.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("MY NOTIFICATIONS (Unread: 0)"));
        assertTrue(output.contains("You have no order notifications yet."));
    }

    @Test
    @DisplayName("Test 02 - Notification list display, individual mark-as-read, and mark-all-as-read")
    void testNotificationListAndMarkAsReadWorkflow() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsCustomer(42L);

        List<K2639217_Notification> store = new ArrayList<>();
        K2639217_Notification n1 = new K2639217_Notification();
        n1.setId(101L);
        n1.setCustomerId(42L);
        n1.setOrderId(10L);
        n1.setOrderCode("ORD-20261211-000010");
        n1.setNewStatus(K2639217_OrderStatus.CONFIRMED);
        n1.setMessage("Order ORD-20261211-000010 has been confirmed.");
        n1.setRead(false);
        n1.setCreatedAt(LocalDateTime.of(2026, 12, 11, 10, 0));
        store.add(n1);

        K2639217_Notification n2 = new K2639217_Notification();
        n2.setId(102L);
        n2.setCustomerId(42L);
        n2.setOrderId(10L);
        n2.setOrderCode("ORD-20261211-000010");
        n2.setNewStatus(K2639217_OrderStatus.PROCESSING);
        n2.setMessage("Order ORD-20261211-000010 is now being processed.");
        n2.setRead(false);
        n2.setCreatedAt(LocalDateTime.of(2026, 12, 11, 11, 0));
        store.add(n2);

        K2639217_NotificationService stubService = new K2639217_NotificationService(
                new K2639217_NotificationRepository(), session, this::dummyConnection) {
            @Override
            public List<K2639217_Notification> getCustomerNotifications() {
                return store;
            }

            @Override
            public int getUnreadCount() {
                return (int) store.stream().filter(n -> !n.isRead()).count();
            }

            @Override
            public boolean markNotificationRead(long notificationId) {
                for (K2639217_Notification n : store) {
                    if (n.getId() == notificationId) {
                        if (!n.isRead()) {
                            n.setRead(true);
                            return true;
                        }
                        return false;
                    }
                }
                throw new IllegalArgumentException("Notification not found.");
            }

            @Override
            public int markAllRead() {
                int count = 0;
                for (K2639217_Notification n : store) {
                    if (!n.isRead()) {
                        n.setRead(true);
                        count++;
                    }
                }
                return count;
            }
        };

        // Choose [1] Mark single -> enter invalid 999 -> back to menu -> [1] Mark single -> 101 -> [2] Mark all -> [0] Back
        String simulatedInput = "1\n999\n1\n101\n2\n0\n";
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(baos, true, StandardCharsets.UTF_8);
        K2639217_CliInput input = new K2639217_CliInput(
                new ByteArrayInputStream(simulatedInput.getBytes(StandardCharsets.UTF_8)), out, false);
        K2639217_CliNotificationHandler handler = new K2639217_CliNotificationHandler(
                input, new K2639217_CliFormatter(out, false), out, stubService, session);

        handler.runMenu();

        String output = baos.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("MY NOTIFICATIONS (Unread: 2)"));
        assertTrue(output.contains("ORD-20261211-000010"));
        assertTrue(output.contains("Notification not found."));
        assertTrue(output.contains("Notification #101 marked as read."));
        assertTrue(output.contains("1 notification(s) marked as read."));
        assertTrue(output.contains("MY NOTIFICATIONS (Unread: 0)"));
    }
}
