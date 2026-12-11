package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DashboardRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_NotificationRepository;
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
import com.freshmart.service.K2639217_NotificationService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.InputStream;
import java.io.PrintStream;
import java.sql.SQLException;
import java.time.Clock;

/**
 * CLI-only application entry point and dependency bootstrapper (CLI01).
 * Reuses all existing backend repositories, services, and SessionManager
 * without initializing any Swing GUI components.
 */
public class K2639217_CliApplication {

    private final PrintStream out;
    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final K2639217_CliAuthHandler authHandler;
    private final K2639217_CliProductHandler productHandler;
    private final K2639217_CliCategoryHandler categoryHandler;
    private final K2639217_CliInventoryHandler inventoryHandler;
    private final K2639217_CliCatalogueHandler catalogueHandler;
    private final K2639217_CliCartHandler cartHandler;
    private final K2639217_CliInvoiceHandler invoiceHandler;
    private final K2639217_CliCheckoutHandler checkoutHandler;
    private final K2639217_CliCustomerOrderHandler customerOrderHandler;
    private final K2639217_CliAdminOrderHandler adminOrderHandler;
    private final K2639217_CliDashboardHandler dashboardHandler;
    private final K2639217_CliNotificationHandler notificationHandler;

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
    private final K2639217_NotificationService notificationService;

    public K2639217_CliApplication(InputStream in, PrintStream out, boolean allowSystemConsole) {
        this.out = out;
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
        this.notificationService = new K2639217_NotificationService(
                new K2639217_NotificationRepository(), sessionManager, dbConn::getConnection);
        this.authHandler = new K2639217_CliAuthHandler(
                input, formatter, out, authService, cartService, sessionManager);
        this.productHandler = new K2639217_CliProductHandler(
                input, formatter, out, productService, categoryService, sessionManager);
        this.categoryHandler = new K2639217_CliCategoryHandler(
                input, formatter, out, categoryService, sessionManager);
        this.inventoryHandler = new K2639217_CliInventoryHandler(
                input, formatter, out, inventoryService, productService, categoryService, sessionManager);
        this.catalogueHandler = new K2639217_CliCatalogueHandler(
                input, formatter, out, productService, categoryService, cartService, sessionManager);
        this.cartHandler = new K2639217_CliCartHandler(
                input, formatter, out, cartService, sessionManager);
        this.invoiceHandler = new K2639217_CliInvoiceHandler(
                input, formatter, out, invoiceService, sessionManager);
        this.checkoutHandler = new K2639217_CliCheckoutHandler(
                input, formatter, out, orderService, cartService, authService, invoiceHandler, sessionManager);
        this.customerOrderHandler = new K2639217_CliCustomerOrderHandler(
                input, formatter, out, orderService, invoiceService, invoiceHandler, sessionManager);
        this.adminOrderHandler = new K2639217_CliAdminOrderHandler(
                input, formatter, out, orderService, invoiceService, invoiceHandler, sessionManager);
        this.dashboardHandler = new K2639217_CliDashboardHandler(
                input, formatter, out, dashboardService, cartService, sessionManager);
        this.notificationHandler = new K2639217_CliNotificationHandler(
                input, formatter, out, notificationService, sessionManager);
    }

    /**
     * Package-private constructor for isolated CLI workflow testing with injected services.
     */
    K2639217_CliApplication(InputStream in,
                            PrintStream out,
                            K2639217_SessionManager sessionManager,
                            K2639217_AuthService authService,
                            K2639217_CartService cartService) {
        this(in, out, sessionManager, authService, cartService, null, null, null);
    }

    /**
     * Package-private constructor for isolated CLI02/CLI03 workflow testing with injected services.
     */
    K2639217_CliApplication(InputStream in,
                            PrintStream out,
                            K2639217_SessionManager sessionManager,
                            K2639217_AuthService authService,
                            K2639217_CartService cartService,
                            K2639217_ProductService productService,
                            K2639217_CategoryService categoryService,
                            K2639217_InventoryService inventoryService) {
        this.out = out;
        this.input = new K2639217_CliInput(in, out, false);
        this.formatter = new K2639217_CliFormatter(out, false);
        this.sessionManager = sessionManager;
        this.authService = authService;
        this.productService = productService;
        this.categoryService = categoryService;
        this.inventoryService = inventoryService;
        this.billingService = null;
        this.cartService = cartService;
        this.orderService = null;
        this.invoiceService = null;
        this.dashboardService = null;
        this.notificationService = null;
        this.authHandler = new K2639217_CliAuthHandler(
                input, formatter, out, authService, cartService, sessionManager);
        this.productHandler = productService != null && categoryService != null
                ? new K2639217_CliProductHandler(input, formatter, out, productService, categoryService, sessionManager)
                : null;
        this.categoryHandler = categoryService != null
                ? new K2639217_CliCategoryHandler(input, formatter, out, categoryService, sessionManager)
                : null;
        this.inventoryHandler = inventoryService != null && productService != null && categoryService != null
                ? new K2639217_CliInventoryHandler(input, formatter, out, inventoryService, productService, categoryService, sessionManager)
                : null;
        this.catalogueHandler = productService != null && categoryService != null && cartService != null
                ? new K2639217_CliCatalogueHandler(input, formatter, out, productService, categoryService, cartService, sessionManager)
                : null;
        this.cartHandler = cartService != null
                ? new K2639217_CliCartHandler(input, formatter, out, cartService, sessionManager)
                : null;
        this.invoiceHandler = null;
        this.checkoutHandler = null;
        this.customerOrderHandler = null;
        this.adminOrderHandler = null;
        this.dashboardHandler = null;
        this.notificationHandler = null;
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
                        if (authHandler.signIn()) {
                            routeAuthenticatedSession();
                        }
                        break;
                    case 2:
                        authHandler.registerCustomer();
                        break;
                    case 3:
                        authService.startGuestSession();
                        runGuestMenu();
                        break;
                    case 0:
                        cartService.clearGuestCart();
                        authService.logout();
                        formatter.printSuccess("Thank you for using FreshMart Grocery Delivery System. Goodbye!");
                        running = false;
                        break;
                    default:
                        formatter.printError("Unsupported option.");
                        break;
                }
            } catch (K2639217_CliInput.EndOfInputException ex) {
                cartService.clearGuestCart();
                authService.logout();
                formatter.printWarning("Input stream ended. Exiting FreshMart CLI.");
                running = false;
            }
        }
    }

    private void routeAuthenticatedSession() {
        if (sessionManager.isAdministrator()) {
            runAdministratorMenu();
        } else if (sessionManager.isCustomer()) {
            runCustomerMenu();
        } else {
            formatter.printError("Authenticated session is invalid.");
        }
    }

    private void runAdministratorMenu() {
        while (sessionManager.isAdministrator()) {
            K2639217_Administrator admin = sessionManager.getCurrentAdministrator();
            String adminName = admin != null && admin.getUsername() != null
                    ? admin.getUsername()
                    : sessionManager.getActorIdentifier();
            out.println();
            out.println("========================================");
            out.println("          ADMINISTRATOR MENU");
            out.println("========================================");
            out.println("Signed in as: " + adminName + " (Admin ID: " + sessionManager.getUserId() + ")");
            out.println("[1] Dashboard");
            out.println("[2] Product Management");
            out.println("[3] Category Management");
            out.println("[4] Inventory Management");
            out.println("[5] Order Management");
            out.println("[6] Stock Movement History");
            out.println("[7] Change Password");
            out.println("[0] Logout");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-7]: ", 0, 7);
            switch (choice) {
                case 1:
                    if (dashboardHandler != null) {
                        K2639217_CliDashboardHandler.DashboardExitAction act = dashboardHandler.runAdminDashboard();
                        if (act == K2639217_CliDashboardHandler.DashboardExitAction.ADMIN_PRODUCTS && productHandler != null) {
                            productHandler.runMenu();
                        } else if (act == K2639217_CliDashboardHandler.DashboardExitAction.ADMIN_INVENTORY && inventoryHandler != null) {
                            inventoryHandler.runMenu();
                        } else if (act == K2639217_CliDashboardHandler.DashboardExitAction.ADMIN_ORDERS && adminOrderHandler != null) {
                            adminOrderHandler.runMenu();
                        }
                    } else {
                        formatter.printInfo("Administrator Dashboard service is not configured.");
                    }
                    break;
                case 2:
                    if (productHandler != null) {
                        productHandler.runMenu();
                    } else {
                        formatter.printInfo("Product Management service is not configured.");
                    }
                    break;
                case 3:
                    if (categoryHandler != null) {
                        categoryHandler.runMenu();
                    } else {
                        formatter.printInfo("Category Management service is not configured.");
                    }
                    break;
                case 4:
                    if (inventoryHandler != null) {
                        inventoryHandler.runMenu();
                    } else {
                        formatter.printInfo("Inventory Management service is not configured.");
                    }
                    break;
                case 5:
                    if (adminOrderHandler != null) {
                        adminOrderHandler.runMenu();
                    } else {
                        formatter.printInfo("Order Management service is not configured.");
                    }
                    break;
                case 6:
                    if (inventoryHandler != null) {
                        inventoryHandler.viewStockMovementHistory();
                    } else {
                        formatter.printInfo("Stock Movement History service is not configured.");
                    }
                    break;
                case 7:
                    authHandler.changePassword();
                    break;
                case 0:
                    if (input.readConfirmation("Are you sure you want to logout?")) {
                        authService.logout();
                        formatter.printSuccess("You have been logged out.");
                        return;
                    }
                    break;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
    }

    private void runCustomerMenu() {
        while (sessionManager.isCustomer()) {
            K2639217_Customer customer = sessionManager.getCurrentCustomer();
            String customerName = customer != null && customer.getFullName() != null
                    ? customer.getFullName()
                    : sessionManager.getActorIdentifier();
            out.println();
            out.println("========================================");
            out.println("              CUSTOMER MENU");
            out.println("========================================");
            out.println("Signed in as: " + customerName + " (Customer ID: " + sessionManager.getCustomerId() + ")");
            out.println("[1] Dashboard");
            out.println("[2] Browse Products");
            out.println("[3] Search Products");
            out.println("[4] Shopping Cart");
            out.println("[5] Checkout");
            out.println("[6] My Orders");
            out.println("[7] View Invoice");
            out.println("[8] My Profile");
            out.println("[9] Change Password");
            out.println("[10] My Notifications (" + getSafeUnreadCountLabel() + ")");
            out.println("[0] Logout");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-10]: ", 0, 10);
            switch (choice) {
                case 1:
                    if (dashboardHandler != null) {
                        K2639217_CliDashboardHandler.DashboardExitAction act = dashboardHandler.runCustomerDashboard();
                        if (act == K2639217_CliDashboardHandler.DashboardExitAction.CUSTOMER_BROWSE) {
                            runShopLoop(true, false);
                        } else if (act == K2639217_CliDashboardHandler.DashboardExitAction.CUSTOMER_CART) {
                            runShopLoop(false, true);
                        } else if (act == K2639217_CliDashboardHandler.DashboardExitAction.CUSTOMER_ORDERS
                                && customerOrderHandler != null) {
                            customerOrderHandler.runMenu();
                        }
                    } else {
                        formatter.printInfo("Customer Dashboard service is not configured.");
                    }
                    break;
                case 2:
                    runShopLoop(true, false);
                    break;
                case 3:
                    runShopLoop(false, false);
                    break;
                case 4:
                    runShopLoop(false, true);
                    break;
                case 5:
                    if (checkoutHandler != null) {
                        checkoutHandler.runCheckout();
                    } else {
                        formatter.printInfo("Checkout service is not configured.");
                    }
                    break;
                case 6:
                    if (customerOrderHandler != null) {
                        customerOrderHandler.runMenu();
                    } else {
                        formatter.printInfo("Order History service is not configured.");
                    }
                    break;
                case 7:
                    if (invoiceHandler != null) {
                        invoiceHandler.lookupAndManageInvoice();
                    } else {
                        formatter.printInfo("Invoice service is not configured.");
                    }
                    break;
                case 8:
                    authHandler.manageCustomerProfile();
                    break;
                case 9:
                    authHandler.changePassword();
                    break;
                case 10:
                    if (notificationHandler != null) {
                        notificationHandler.runMenu();
                    } else {
                        formatter.printInfo("Notification service is not configured.");
                    }
                    break;
                case 0:
                    if (input.readConfirmation("Are you sure you want to logout?")) {
                        authService.logout();
                        formatter.printSuccess("You have been logged out.");
                        return;
                    }
                    break;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
    }

    private String getSafeUnreadCountLabel() {
        if (notificationService == null) {
            return "0 Unread";
        }
        try {
            return notificationService.getUnreadCount() + " Unread";
        } catch (SQLException | RuntimeException ex) {
            return "0 Unread";
        }
    }

    /**
     * Iterative coordinator between Product Catalogue/Search and Shopping Cart.
     * Returns true only when a Guest transitions to Sign In and authenticates.
     */
    private boolean runShopLoop(boolean browseMode, boolean startInCart) {
        if (catalogueHandler == null || cartHandler == null) {
            formatter.printInfo("Catalogue or Shopping Cart service is not configured.");
            return false;
        }
        boolean inCart = startInCart;
        boolean useBrowse = browseMode;
        while (sessionManager.isCustomer() || sessionManager.isGuest()) {
            if (!inCart) {
                boolean goToCart = useBrowse
                        ? catalogueHandler.browseCatalogue()
                        : catalogueHandler.searchProducts();
                if (!goToCart) {
                    return false;
                }
                inCart = true;
            } else {
                K2639217_CliCartHandler.CartExitAction action = cartHandler.runMenu();
                switch (action) {
                    case CONTINUE_SHOPPING:
                        inCart = false;
                        useBrowse = true;
                        break;
                    case PROCEED_TO_CHECKOUT:
                        if (checkoutHandler != null) {
                            checkoutHandler.runCheckout();
                        } else {
                            formatter.printInfo("Checkout service is not configured.");
                        }
                        return false;
                    case SIGN_IN:
                        if (authHandler.signIn()) {
                            return sessionManager.isCustomer() || sessionManager.isAdministrator();
                        }
                        break;
                    case REGISTER:
                        authHandler.registerCustomer();
                        break;
                    case BACK:
                    default:
                        return false;
                }
            }
        }
        return false;
    }

    private void runGuestMenu() {
        boolean inGuestMenu = true;
        while (inGuestMenu && sessionManager.isGuest()) {
            out.println();
            out.println("========================================");
            out.println("               GUEST MENU");
            out.println("========================================");
            out.println("[1] Dashboard");
            out.println("[2] Browse Products");
            out.println("[3] Search Products");
            out.println("[4] Shopping Cart");
            out.println("[5] Sign In");
            out.println("[6] Create Account");
            out.println("[0] Exit Guest Mode");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-6]: ", 0, 6);
            switch (choice) {
                case 1:
                    if (dashboardHandler != null) {
                        K2639217_CliDashboardHandler.DashboardExitAction act = dashboardHandler.runGuestDashboard();
                        if (act == K2639217_CliDashboardHandler.DashboardExitAction.GUEST_BROWSE) {
                            if (runShopLoop(true, false)) {
                                inGuestMenu = false;
                                routeAuthenticatedSession();
                            }
                        } else if (act == K2639217_CliDashboardHandler.DashboardExitAction.GUEST_CART) {
                            if (runShopLoop(false, true)) {
                                inGuestMenu = false;
                                routeAuthenticatedSession();
                            }
                        } else if (act == K2639217_CliDashboardHandler.DashboardExitAction.GUEST_SIGN_IN) {
                            if (authHandler.signIn()) {
                                inGuestMenu = false;
                                routeAuthenticatedSession();
                            }
                        } else if (act == K2639217_CliDashboardHandler.DashboardExitAction.GUEST_REGISTER) {
                            authHandler.registerCustomer();
                        }
                    } else {
                        formatter.printInfo("Guest Dashboard service is not configured.");
                    }
                    break;
                case 2:
                    if (runShopLoop(true, false)) {
                        inGuestMenu = false;
                        routeAuthenticatedSession();
                    }
                    break;
                case 3:
                    if (runShopLoop(false, false)) {
                        inGuestMenu = false;
                        routeAuthenticatedSession();
                    }
                    break;
                case 4:
                    if (runShopLoop(false, true)) {
                        inGuestMenu = false;
                        routeAuthenticatedSession();
                    }
                    break;
                case 5:
                    if (authHandler.signIn()) {
                        inGuestMenu = false;
                        routeAuthenticatedSession();
                    }
                    break;
                case 6:
                    authHandler.registerCustomer();
                    break;
                case 0:
                    if (input.readConfirmation("Exit guest mode? Any temporary guest cart items will be cleared.")) {
                        cartService.clearGuestCart();
                        authService.logout();
                        formatter.printInfo("Exited guest mode.");
                        inGuestMenu = false;
                    }
                    break;
                default:
                    formatter.printError("Unsupported option.");
                    break;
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
