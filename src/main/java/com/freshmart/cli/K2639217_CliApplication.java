package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DashboardRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_PaymentRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_BillingService;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_CategoryBasedBillingStrategy;
import com.freshmart.service.K2639217_CategoryService;
import com.freshmart.service.K2639217_DashboardService;
import com.freshmart.service.K2639217_InventoryService;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.InputStream;
import java.io.PrintStream;
import java.time.Clock;

/**
 * CLI-only application entry point and dependency bootstrapper (CLI01).
 * Reuses all existing backend repositories, services, and SessionManager
 * without initializing any Swing GUI components.
 */
public class K2639217_CliApplication {

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;

    private final K2639217_SessionManager sessionManager;
    private final K2639217_AuthService authService;
    private final K2639217_ProductService productService;
    private final K2639217_CategoryService categoryService;
    private final K2639217_InventoryService inventoryService;
    private final K2639217_BillingService billingService;
    private final K2639217_CartService cartService;
    private final K2639217_OrderService orderService;
    private final K2639217_InvoiceService invoiceService;
    private final K2639217_DashboardService dashboardService;

    public K2639217_CliApplication(InputStream in, PrintStream out, boolean allowSystemConsole) {
        this.input = new K2639217_CliInput(in, out, allowSystemConsole);
        this.formatter = new K2639217_CliFormatter(out, false);
        this.sessionManager = K2639217_SessionManager.getInstance();

        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        try {
            config.load();
        } catch (IllegalStateException ignored) {
            // Handled gracefully when database operations execute
        }
        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);

        K2639217_UserRepository userRepo = new K2639217_UserRepository();
        K2639217_CustomerRepository customerRepo = new K2639217_CustomerRepository();
        K2639217_CategoryRepository categoryRepo = new K2639217_CategoryRepository();
        K2639217_ProductRepository productRepo = new K2639217_ProductRepository();
        K2639217_StockMovementRepository movementRepo = new K2639217_StockMovementRepository();
        K2639217_CartRepository cartRepo = new K2639217_CartRepository();
        K2639217_OrderRepository orderRepo = new K2639217_OrderRepository();
        K2639217_InvoiceRepository invoiceRepo = new K2639217_InvoiceRepository(orderRepo);
        K2639217_PaymentRepository paymentRepo = new K2639217_PaymentRepository();
        K2639217_DeliveryTimeSlotRepository slotRepo = new K2639217_DeliveryTimeSlotRepository();

        this.authService = new K2639217_AuthService(userRepo, customerRepo, sessionManager, dbConn);
        this.productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager, dbConn);
        this.categoryService = new K2639217_CategoryService(categoryRepo, sessionManager);
        this.inventoryService = new K2639217_InventoryService(productRepo, movementRepo, sessionManager, dbConn);
        this.billingService = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), categoryRepo, dbConn::getConnection);
        this.cartService = new K2639217_CartService(
                cartRepo, productRepo, sessionManager, dbConn::getConnection, billingService);
        this.orderService = new K2639217_OrderService(
                orderRepo, invoiceRepo, paymentRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService, sessionManager,
                Clock.system(K2639217_OrderService.BUSINESS_ZONE), dbConn::getConnection);
        this.invoiceService = new K2639217_InvoiceService(invoiceRepo, sessionManager, dbConn::getConnection);
        this.dashboardService = new K2639217_DashboardService(
                new K2639217_DashboardRepository(), categoryRepo, sessionManager,
                Clock.system(K2639217_DashboardService.BUSINESS_ZONE), dbConn::getConnection);
    }

    public static void main(String[] args) {
        new K2639217_CliApplication(System.in, System.out, true).run();
    }

    /**
     * Iterative main menu loop avoiding recursive menu calls.
     */
    public void run() {
        boolean running = true;
        while (running) {
            try {
                formatter.printMainMenu();
                int choice = input.readMenuChoice("Select an option [0-3]: ", 0, 3);
                switch (choice) {
                    case 1:
                        formatter.printInfo("Sign In workflow will be connected in CLI02.");
                        break;
                    case 2:
                        formatter.printInfo("Customer Registration workflow will be connected in CLI02.");
                        break;
                    case 3:
                        formatter.printInfo("Guest mode workflow will be connected in CLI02.");
                        break;
                    case 0:
                        sessionManager.logout();
                        formatter.printSuccess("Thank you for using FreshMart Grocery Delivery System. Goodbye!");
                        running = false;
                        break;
                    default:
                        formatter.printError("Unsupported option.");
                        break;
                }
            } catch (K2639217_CliInput.EndOfInputException ex) {
                formatter.printWarning("Input stream ended. Exiting FreshMart CLI.");
                running = false;
            }
        }
    }

    public K2639217_AuthService getAuthService() { return authService; }
    public K2639217_ProductService getProductService() { return productService; }
    public K2639217_CategoryService getCategoryService() { return categoryService; }
    public K2639217_InventoryService getInventoryService() { return inventoryService; }
    public K2639217_BillingService getBillingService() { return billingService; }
    public K2639217_CartService getCartService() { return cartService; }
    public K2639217_OrderService getOrderService() { return orderService; }
    public K2639217_InvoiceService getInvoiceService() { return invoiceService; }
    public K2639217_DashboardService getDashboardService() { return dashboardService; }
}
