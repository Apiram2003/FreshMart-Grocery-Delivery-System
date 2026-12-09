package com.freshmart.gui;

import static org.junit.jupiter.api.Assertions.*;

import com.freshmart.K2639217_Main;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AG03.3 GUI Navigation & CSV Escaping Tests")
class K2639217_GuiAndNavigationTest {

    @AfterEach
    void resetSession() {
        K2639217_SessionManager.getInstance().logout();
    }

    @Test
    @DisplayName("CSV export escaping neutralizes spreadsheet formula injection and escapes quotes")
    void testCsvEscapingAndFormulaProtection() {
        assertEquals("\"'=SUM(A1:A2)\"", K2639217_InventoryPanel.escapeCsvText("=SUM(A1:A2)"));
        assertEquals("\"'+1+1\"", K2639217_InventoryPanel.escapeCsvText("+1+1"));
        assertEquals("\"'-cmd\"", K2639217_InventoryPanel.escapeCsvText("-cmd"));
        assertEquals("\"'@SUM\"", K2639217_InventoryPanel.escapeCsvText("@SUM"));
        assertEquals("\"Fresh \"\"Organic\"\" Carrot\"",
                K2639217_InventoryPanel.escapeCsvText("Fresh \"Organic\" Carrot"));
        assertEquals("\"\"", K2639217_InventoryPanel.escapeCsvText(null));
    }

    @Test
    @DisplayName("Main rejects unauthorized navigation to Admin and Customer home screens")
    void testUnauthorizedNavigationRejected() {
        K2639217_Main app = new K2639217_Main();
        app.getSessionManager().startGuestSession();

        assertThrows(SecurityException.class, app::showAdministratorHome);
        assertThrows(SecurityException.class, app::showCustomerHome);

        // Customer cannot open Admin home
        K2639217_Customer customer = new K2639217_Customer(
                10L, 20L, "c@e.com", "c@e.com", "200012345678", "Test", "+94771234567", "Colombo");
        app.getSessionManager().loginAsCustomer(customer);
        assertThrows(SecurityException.class, app::showAdministratorHome);

        app.performLogout();
        assertTrue(app.getSessionManager().isGuest());
    }
}
