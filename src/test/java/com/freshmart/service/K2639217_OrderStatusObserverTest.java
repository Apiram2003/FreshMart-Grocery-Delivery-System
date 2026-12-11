package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_OrderStatusEvent;
import com.freshmart.repository.K2639217_NotificationRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M04.3 Observer Pattern Unit Tests")
class K2639217_OrderStatusObserverTest {

    private Connection dummyConnection() {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> null);
    }

    private K2639217_OrderStatusEvent sampleEvent(K2639217_OrderStatus prev, K2639217_OrderStatus next) {
        return new K2639217_OrderStatusEvent(
                10L,
                "ORD-20261211-000010",
                55L,
                prev,
                next,
                "cust@freshmart.lk",
                LocalDateTime.of(2026, 12, 11, 10, 30)
        );
    }

    @Test
    @DisplayName("Test 01 - Observer registration, duplicate prevention, and removal")
    void testRegistrationDuplicatePreventionAndRemoval() {
        K2639217_OrderStatusPublisher publisher = new K2639217_OrderStatusPublisher();
        K2639217_OrderStatusObserver obsA = (conn, event) -> {};
        K2639217_OrderStatusObserver obsB = (conn, event) -> {};

        assertThrows(NullPointerException.class, () -> publisher.registerObserver(null));

        publisher.registerObserver(obsA);
        publisher.registerObserver(obsA); // duplicate ignored
        publisher.registerObserver(obsB);
        assertEquals(2, publisher.getObserverCount());

        publisher.removeObserver(obsA);
        assertEquals(1, publisher.getObserverCount());
        publisher.removeObserver(obsB);
        assertEquals(0, publisher.getObserverCount());
    }

    @Test
    @DisplayName("Test 02 - Multiple observers receive published event payload")
    void testMultipleObserversReceiveEvent() throws SQLException {
        K2639217_OrderStatusPublisher publisher = new K2639217_OrderStatusPublisher();
        List<String> received = new ArrayList<>();

        publisher.registerObserver((conn, event) -> received.add("O1:" + event.getTransitionKey()));
        publisher.registerObserver((conn, event) -> received.add("O2:" + event.getOrderCode()));

        K2639217_OrderStatusEvent event = sampleEvent(K2639217_OrderStatus.CONFIRMED, K2639217_OrderStatus.PROCESSING);
        publisher.notifyObservers(dummyConnection(), event);

        assertEquals(List.of("O1:CONFIRMED_TO_PROCESSING", "O2:ORD-20261211-000010"), received);
    }

    @Test
    @DisplayName("Test 03 - Event payload immutability and transition key generation")
    void testEventPayloadAndTransitionKeys() {
        K2639217_OrderStatusEvent initEvent = sampleEvent(null, K2639217_OrderStatus.CONFIRMED);
        assertNull(initEvent.getPreviousStatus());
        assertEquals(K2639217_OrderStatus.CONFIRMED, initEvent.getNewStatus());
        assertEquals("INIT_TO_CONFIRMED", initEvent.getTransitionKey());
        assertEquals(10L, initEvent.getOrderId());
        assertEquals(55L, initEvent.getCustomerId());
        assertEquals("ORD-20261211-000010", initEvent.getOrderCode());
        assertEquals("cust@freshmart.lk", initEvent.getChangedBy());
        assertEquals(LocalDateTime.of(2026, 12, 11, 10, 30), initEvent.getOccurredAt());
    }

    @Test
    @DisplayName("Test 04 - Customer notification message formatting for all six statuses")
    void testMessageFormattingForAllSixStatuses() {
        String code = "ORD-20261211-000010";
        for (K2639217_OrderStatus status : K2639217_OrderStatus.values()) {
            String msg = K2639217_CustomerNotificationObserver.formatCustomerMessage(code, status);
            assertNotNull(msg);
            assertFalse(msg.isBlank());
            assertTrue(msg.contains(code), "Message must include order reference for " + status);
        }
    }

    @Test
    @DisplayName("Test 05 - Observer SQLException propagates to trigger transaction rollback")
    void testObserverExceptionPropagation() {
        K2639217_OrderStatusPublisher publisher = new K2639217_OrderStatusPublisher();
        publisher.registerObserver((conn, event) -> {
            throw new SQLException("Simulated notification failure");
        });

        SQLException ex = assertThrows(SQLException.class, () ->
                publisher.notifyObservers(dummyConnection(), sampleEvent(null, K2639217_OrderStatus.CONFIRMED)));
        assertTrue(ex.getMessage().contains("Simulated notification failure"));
    }

    @Test
    @DisplayName("Test 06 - NotificationService rejects Guest and Admin sessions")
    void testNotificationServiceRoleRestrictions() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        K2639217_NotificationService service = new K2639217_NotificationService(
                new K2639217_NotificationRepository(), session, this::dummyConnection);

        // Guest session
        assertThrows(SecurityException.class, service::getCustomerNotifications);
        assertThrows(SecurityException.class, service::getUnreadCount);
        assertThrows(SecurityException.class, () -> service.markNotificationRead(1L));
        assertThrows(SecurityException.class, service::markAllRead);

        // Admin session
        session.loginAsAdministrator(1L);
        assertThrows(SecurityException.class, service::getCustomerNotifications);
        assertThrows(SecurityException.class, service::getUnreadCount);
        assertThrows(SecurityException.class, () -> service.markNotificationRead(1L));
        assertThrows(SecurityException.class, service::markAllRead);

        // Customer session with invalid notification ID
        session.loginAsCustomer(55L);
        assertThrows(IllegalArgumentException.class,
                () -> service.markNotificationRead(dummyConnection(), 0L));
    }
}
