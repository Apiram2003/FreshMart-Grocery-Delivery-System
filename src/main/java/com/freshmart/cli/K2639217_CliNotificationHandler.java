package com.freshmart.cli;

import com.freshmart.model.K2639217_Notification;
import com.freshmart.service.K2639217_NotificationService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for customer in-app order notifications (M04).
 */
public class K2639217_CliNotificationHandler {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_NotificationService notificationService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliNotificationHandler(K2639217_CliInput input,
                                           K2639217_CliFormatter formatter,
                                           PrintStream out,
                                           K2639217_NotificationService notificationService,
                                           K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.notificationService = Objects.requireNonNull(notificationService, "NotificationService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    public void runMenu() {
        if (!sessionManager.isCustomer()) {
            formatter.printError("Authenticated customer access is required.");
            return;
        }
        while (sessionManager.isCustomer()) {
            try {
                List<K2639217_Notification> notifications = notificationService.getCustomerNotifications();
                int unreadCount = notificationService.getUnreadCount();

                formatter.printSectionHeader("MY NOTIFICATIONS (Unread: " + unreadCount + ")");
                if (notifications.isEmpty()) {
                    formatter.printInfo("You have no order notifications yet.");
                } else {
                    List<String[]> rows = new ArrayList<>(notifications.size());
                    for (K2639217_Notification n : notifications) {
                        rows.add(new String[]{
                                String.valueOf(n.getId()),
                                n.getOrderCode(),
                                n.getNewStatus().getDisplayName(),
                                n.isRead() ? "Read" : "UNREAD",
                                n.getCreatedAt() != null ? n.getCreatedAt().format(TS_FMT) : "-",
                                n.getMessage()
                        });
                    }
                    formatter.printTable(
                            new String[]{"ID", "Order Ref", "Status", "State", "Created", "Message"},
                            rows,
                            "You have no order notifications yet."
                    );
                }

                out.println("[1] Mark Notification as Read  [2] Mark All as Read  [3] Refresh  [0] Back");
                int choice = input.readMenuChoice("Select an option [0-3]: ", 0, 3);
                switch (choice) {
                    case 1:
                        markSingleRead(notifications);
                        break;
                    case 2:
                        int marked = notificationService.markAllRead();
                        formatter.printSuccess(marked + " notification(s) marked as read.");
                        break;
                    case 3:
                        break;
                    case 0:
                        return;
                    default:
                        formatter.printError("Unsupported option.");
                        break;
                }
            } catch (K2639217_CliInput.BackNavigationException back) {
                return;
            } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
                formatter.printError(ex.getMessage());
            } catch (SQLException ex) {
                formatter.printError("Unable to load notifications due to a database error.");
            }
        }
    }

    private void markSingleRead(List<K2639217_Notification> notifications) throws SQLException {
        if (notifications.isEmpty()) {
            formatter.printInfo("No notifications available to mark as read.");
            return;
        }
        long id = input.readPositiveInt("Enter Notification ID (or 'b' to back): ");
        boolean updated = notificationService.markNotificationRead(id);
        if (updated) {
            formatter.printSuccess("Notification #" + id + " marked as read.");
        } else {
            formatter.printInfo("Notification #" + id + " was already marked as read.");
        }
    }
}
