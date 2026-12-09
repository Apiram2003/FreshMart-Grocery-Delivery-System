package com.freshmart;

import com.formdev.flatlaf.FlatLightLaf;
import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.gui.K2639217_AdminDashboardPanel;
import com.freshmart.gui.K2639217_AdminOrderManagementPanel;
import com.freshmart.gui.K2639217_CategoryPanel;
import com.freshmart.gui.K2639217_CheckoutPanel;
import com.freshmart.gui.K2639217_CustomerDashboardPanel;
import com.freshmart.gui.K2639217_CustomerOrderHistoryPanel;
import com.freshmart.gui.K2639217_GuestDashboardPanel;
import com.freshmart.gui.K2639217_InventoryPanel;
import com.freshmart.gui.K2639217_ProductCataloguePanel;
import com.freshmart.gui.K2639217_ProductPanel;
import com.freshmart.gui.K2639217_ShoppingCartPanel;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DashboardRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_OrderRepository;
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

import javax.swing.*;
import java.awt.*;
import java.time.Clock;
import java.util.Arrays;
import java.util.prefs.Preferences;

/**
 * Main application entry point for FreshMart Grocery Delivery System.
 * Manages single-frame CardLayout navigation, shared SessionManager,
 * and recovered M01-M05 services.
 */
public class K2639217_Main {

    public static final Color PRIMARY_GREEN = new Color(0x16804B);
    public static final Color DARK_GREEN = new Color(0x12653B);
    public static final Color BG_LIGHT = new Color(0xF3F4F6);
    public static final Color WHITE = Color.WHITE;
    public static final Color TEXT_PRIMARY = new Color(0x1F2937);
    public static final Color TEXT_SECONDARY = new Color(0x6B7280);
    public static final Color ERROR_RED = new Color(0xDC2626);
    public static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);

    private static final String PREF_REMEMBER_ID = "rememberedIdentifier";
    private static final String SCREEN_LOGIN = "login";
    private static final String SCREEN_REGISTER = "register";
    private static final String SCREEN_ADMIN_HOME = "admin_home";
    private static final String SCREEN_CUSTOMER_HOME = "customer_home";
    private static final String SCREEN_GUEST_HOME = "guest_home";
    private static final String SCREEN_PROFILE = "profile";
    private static final String SCREEN_CHANGE_PASSWORD = "change_password";

    private final K2639217_SessionManager sessionManager;
    private final K2639217_AuthService authService;
    private final K2639217_ProductService productService;
    private final K2639217_CategoryService categoryService;
    private final K2639217_InventoryService inventoryService;
    private final K2639217_CartService cartService;
    private final K2639217_OrderService orderService;
    private final K2639217_InvoiceService invoiceService;
    private final K2639217_DashboardService dashboardService;
    private final K2639217_ProductRepository productRepository;
    private final K2639217_CategoryRepository categoryRepository;
    private final Preferences preferences;

    private JFrame mainFrame;
    private CardLayout cardLayout;
    private JPanel contentPanel;

    private JPanel adminHomeCard;
    private JPanel customerHomeCard;
    private JPanel guestHomeCard;
    private JPanel profileCard;
    private JPanel changePasswordCard;

    private JTextField loginIdentifierField;
    private JPasswordField loginPasswordField;
    private JCheckBox rememberMeBox;
    private JLabel loginErrorLabel;

    public K2639217_Main() {
        this.sessionManager = K2639217_SessionManager.getInstance();
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        try {
            config.load();
        } catch (IllegalStateException ignored) {
            // Handled gracefully when DB operations run
        }
        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);

        K2639217_UserRepository userRepo = new K2639217_UserRepository();
        K2639217_CustomerRepository customerRepo = new K2639217_CustomerRepository();
        this.categoryRepository = new K2639217_CategoryRepository();
        this.productRepository = new K2639217_ProductRepository();
        K2639217_StockMovementRepository movementRepo = new K2639217_StockMovementRepository();

        K2639217_CartRepository cartRepo = new K2639217_CartRepository();
        K2639217_OrderRepository orderRepo = new K2639217_OrderRepository();
        K2639217_InvoiceRepository invoiceRepo = new K2639217_InvoiceRepository(orderRepo);
        K2639217_DeliveryTimeSlotRepository slotRepo = new K2639217_DeliveryTimeSlotRepository();
        K2639217_BillingService billingService = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), categoryRepository, dbConn::getConnection);

        this.authService = new K2639217_AuthService(userRepo, customerRepo, sessionManager, dbConn);
        this.productService = new K2639217_ProductService(productRepository, movementRepo, sessionManager, dbConn);
        this.categoryService = new K2639217_CategoryService(categoryRepository, sessionManager);
        this.inventoryService = new K2639217_InventoryService(productRepository, movementRepo, sessionManager, dbConn);
        this.cartService = new K2639217_CartService(
                cartRepo, productRepository, sessionManager, dbConn::getConnection, billingService);
        this.orderService = new K2639217_OrderService(
                orderRepo, invoiceRepo, cartRepo, productRepository, categoryRepository,
                slotRepo, customerRepo, movementRepo, billingService, sessionManager,
                Clock.system(K2639217_OrderService.BUSINESS_ZONE), dbConn::getConnection);
        this.invoiceService = new K2639217_InvoiceService(invoiceRepo, sessionManager, dbConn::getConnection);
        this.dashboardService = new K2639217_DashboardService(
                new K2639217_DashboardRepository(), categoryRepository, sessionManager,
                Clock.system(K2639217_DashboardService.BUSINESS_ZONE), dbConn::getConnection);
        this.preferences = Preferences.userNodeForPackage(K2639217_Main.class);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            FlatLightLaf.setup();
            new K2639217_Main().createAndShowApplication();
        });
    }

    public void createAndShowApplication() {
        mainFrame = new JFrame("FreshMart Grocery Delivery System");
        mainFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        mainFrame.setMinimumSize(new Dimension(1366, 768));
        mainFrame.setExtendedState(JFrame.MAXIMIZED_BOTH);

        cardLayout = new CardLayout();
        contentPanel = new JPanel(cardLayout);
        contentPanel.setBackground(BG_LIGHT);

        contentPanel.add(buildLoginPanel(), SCREEN_LOGIN);
        contentPanel.add(buildRegisterPanel(), SCREEN_REGISTER);

        mainFrame.add(contentPanel);
        mainFrame.setVisible(true);
        cardLayout.show(contentPanel, SCREEN_LOGIN);
    }

    public K2639217_SessionManager getSessionManager() {
        return sessionManager;
    }

    // -------------------------------------------------------------------------
    // Shared Login Screen (Task 3)
    // -------------------------------------------------------------------------

    private JPanel buildLoginPanel() {
        JPanel outer = new JPanel(new GridBagLayout());
        outer.setBackground(BG_LIGHT);

        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5E7EB)),
                BorderFactory.createEmptyBorder(28, 36, 28, 36)));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridwidth = 2;

        JLabel brandLabel = new JLabel("FreshMart", SwingConstants.CENTER);
        brandLabel.setFont(new Font("Segoe UI", Font.BOLD, 28));
        brandLabel.setForeground(PRIMARY_GREEN);
        gbc.gridy = 0;
        card.add(brandLabel, gbc);

        JLabel subtitle = new JLabel("Grocery Delivery System", SwingConstants.CENTER);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        subtitle.setForeground(TEXT_SECONDARY);
        gbc.gridy = 1;
        card.add(subtitle, gbc);

        JLabel heading = new JLabel("Welcome Back", SwingConstants.CENTER);
        heading.setFont(new Font("Segoe UI", Font.BOLD, 18));
        heading.setForeground(TEXT_PRIMARY);
        gbc.gridy = 2;
        gbc.insets = new Insets(14, 4, 10, 4);
        card.add(heading, gbc);

        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.gridwidth = 1;
        gbc.gridy = 3;
        card.add(styledLabel("Username or Email:"), gbc);

        loginIdentifierField = new JTextField(22);
        loginIdentifierField.setFont(UI_FONT);
        String remembered = preferences.get(PREF_REMEMBER_ID, "");
        if (!remembered.isEmpty()) {
            loginIdentifierField.setText(remembered);
        }
        gbc.gridx = 1;
        card.add(loginIdentifierField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 4;
        card.add(styledLabel("Password:"), gbc);

        loginPasswordField = new JPasswordField(22);
        loginPasswordField.setFont(UI_FONT);
        char defaultEcho = loginPasswordField.getEchoChar();
        gbc.gridx = 1;
        card.add(loginPasswordField, gbc);

        JCheckBox showPassBox = new JCheckBox("Show Password");
        showPassBox.setBackground(WHITE);
        showPassBox.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        showPassBox.addActionListener(e ->
                loginPasswordField.setEchoChar(showPassBox.isSelected() ? (char) 0 : defaultEcho));
        gbc.gridx = 1;
        gbc.gridy = 5;
        card.add(showPassBox, gbc);

        rememberMeBox = new JCheckBox("Remember Me");
        rememberMeBox.setBackground(WHITE);
        rememberMeBox.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        rememberMeBox.setSelected(!remembered.isEmpty());
        gbc.gridy = 6;
        card.add(rememberMeBox, gbc);

        loginErrorLabel = new JLabel(" ", SwingConstants.CENTER);
        loginErrorLabel.setForeground(ERROR_RED);
        loginErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        gbc.gridx = 0;
        gbc.gridy = 7;
        gbc.gridwidth = 2;
        card.add(loginErrorLabel, gbc);

        JButton signInBtn = primaryButton("Sign In");
        signInBtn.addActionListener(e -> performLogin(signInBtn));
        gbc.gridy = 8;
        card.add(signInBtn, gbc);

        JButton createAccountBtn = secondaryButton("Create Account");
        createAccountBtn.addActionListener(e -> {
            loginErrorLabel.setText(" ");
            cardLayout.show(contentPanel, SCREEN_REGISTER);
        });
        gbc.gridy = 9;
        card.add(createAccountBtn, gbc);

        JButton guestBtn = new JButton("Continue as Guest");
        guestBtn.setFont(UI_FONT);
        guestBtn.setForeground(TEXT_SECONDARY);
        guestBtn.setBackground(WHITE);
        guestBtn.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        guestBtn.addActionListener(e -> enterGuestMode());
        gbc.gridy = 10;
        card.add(guestBtn, gbc);

        outer.add(card);
        return outer;
    }

    private void performLogin(JButton signInBtn) {
        String identifier = loginIdentifierField.getText().trim();
        char[] pwChars = loginPasswordField.getPassword();
        String password = new String(pwChars);
        Arrays.fill(pwChars, '\0');

        if (identifier.isEmpty() || password.isEmpty()) {
            loginErrorLabel.setText("Please enter both username/email and password.");
            return;
        }

        signInBtn.setEnabled(false);
        loginErrorLabel.setText(" ");

        new SwingWorker<Object, Void>() {
            @Override
            protected Object doInBackground() throws Exception {
                K2639217_Administrator admin = authService.loginAdministrator(identifier, password);
                if (admin != null) {
                    return admin;
                }
                K2639217_Customer customer = authService.loginCustomer(identifier, password);
                if (customer != null && cartService.hasGuestItems()) {
                    cartService.transferGuestCartToCustomer();
                }
                return customer;
            }

            @Override
            protected void done() {
                signInBtn.setEnabled(true);
                try {
                    Object result = get();
                    if (result == null) {
                        loginErrorLabel.setText("Invalid username/email or password.");
                        return;
                    }
                    if (rememberMeBox.isSelected()) {
                        preferences.put(PREF_REMEMBER_ID, identifier);
                    } else {
                        preferences.remove(PREF_REMEMBER_ID);
                    }
                    loginPasswordField.setText("");
                    if (result instanceof K2639217_Administrator) {
                        showAdministratorHome();
                    } else if (result instanceof K2639217_Customer) {
                        showCustomerHome();
                    }
                } catch (Exception ex) {
                    loginErrorLabel.setText("Login failed: " + unwrapMessage(ex));
                }
            }
        }.execute();
    }

    // -------------------------------------------------------------------------
    // Customer Registration Screen (Task 4)
    // -------------------------------------------------------------------------

    private JPanel buildRegisterPanel() {
        JPanel outer = new JPanel(new GridBagLayout());
        outer.setBackground(BG_LIGHT);

        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5E7EB)),
                BorderFactory.createEmptyBorder(24, 32, 24, 32)));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridwidth = 2;
        gbc.gridx = 0;

        JLabel title = new JLabel("Create Customer Account", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(PRIMARY_GREEN);
        gbc.gridy = 0;
        card.add(title, gbc);

        gbc.gridwidth = 1;
        JTextField nicField = new JTextField(22);
        JTextField nameField = new JTextField(22);
        JTextField contactField = new JTextField(22);
        JTextField addressField = new JTextField(22);
        JTextField emailField = new JTextField(22);
        JPasswordField passField = new JPasswordField(22);
        JPasswordField confirmField = new JPasswordField(22);
        char defaultEcho = passField.getEchoChar();

        addFormRow(card, gbc, 1, "NIC (e.g. 991234567V / 12 digits):", nicField);
        addFormRow(card, gbc, 2, "Full Name:", nameField);
        addFormRow(card, gbc, 3, "Contact Number (07XXXXXXXX / +94...):", contactField);
        addFormRow(card, gbc, 4, "Delivery Address:", addressField);
        addFormRow(card, gbc, 5, "Email Address:", emailField);
        addFormRow(card, gbc, 6, "Password:", passField);
        addFormRow(card, gbc, 7, "Confirm Password:", confirmField);

        JCheckBox showPw = new JCheckBox("Show Password");
        showPw.setBackground(WHITE);
        showPw.addActionListener(e -> {
            char echo = showPw.isSelected() ? (char) 0 : defaultEcho;
            passField.setEchoChar(echo);
            confirmField.setEchoChar(echo);
        });
        gbc.gridx = 1;
        gbc.gridy = 8;
        card.add(showPw, gbc);

        JLabel regErrorLabel = new JLabel(" ", SwingConstants.CENTER);
        regErrorLabel.setForeground(ERROR_RED);
        gbc.gridx = 0;
        gbc.gridy = 9;
        gbc.gridwidth = 2;
        card.add(regErrorLabel, gbc);

        JButton registerBtn = primaryButton("Register");
        registerBtn.addActionListener(e -> {
            String pw = new String(passField.getPassword());
            String cpw = new String(confirmField.getPassword());
            registerBtn.setEnabled(false);
            regErrorLabel.setText(" ");

            new SwingWorker<K2639217_Customer, Void>() {
                @Override
                protected K2639217_Customer doInBackground() throws Exception {
                    return authService.registerCustomer(
                            nicField.getText(),
                            nameField.getText(),
                            contactField.getText(),
                            addressField.getText(),
                            emailField.getText(),
                            pw,
                            cpw);
                }

                @Override
                protected void done() {
                    registerBtn.setEnabled(true);
                    try {
                        K2639217_Customer created = get();
                        if (created == null) {
                            regErrorLabel.setText("Registration failed. Verify NIC, mobile, email uniqueness, and password rules.");
                            return;
                        }
                        nicField.setText("");
                        nameField.setText("");
                        contactField.setText("");
                        addressField.setText("");
                        emailField.setText("");
                        passField.setText("");
                        confirmField.setText("");
                        JOptionPane.showMessageDialog(mainFrame,
                                "Account registered successfully. Please sign in.",
                                "Registration Complete", JOptionPane.INFORMATION_MESSAGE);
                        cardLayout.show(contentPanel, SCREEN_LOGIN);
                    } catch (Exception ex) {
                        regErrorLabel.setText("Registration error: " + ex.getMessage());
                    }
                }
            }.execute();
        });
        gbc.gridy = 10;
        card.add(registerBtn, gbc);

        JButton backBtn = secondaryButton("Back to Login");
        backBtn.addActionListener(e -> {
            regErrorLabel.setText(" ");
            cardLayout.show(contentPanel, SCREEN_LOGIN);
        });
        gbc.gridy = 11;
        card.add(backBtn, gbc);

        JScrollPane scroll = new JScrollPane(card);
        scroll.setBorder(null);
        outer.add(scroll);
        return outer;
    }

    // -------------------------------------------------------------------------
    // Administrator Home & Navigation (Task 5)
    // -------------------------------------------------------------------------

    public void showAdministratorHome() {
        sessionManager.requireAdministrator();
        removeProtectedCards();

        adminHomeCard = new JPanel(new BorderLayout());
        adminHomeCard.setBackground(BG_LIGHT);

        JPanel navBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        navBar.setBackground(PRIMARY_GREEN);

        JLabel brand = new JLabel("FreshMart Admin  |  " + sessionManager.getActorIdentifier()
                + " (ID: " + sessionManager.getUserId() + ")");
        brand.setForeground(WHITE);
        brand.setFont(new Font("Segoe UI", Font.BOLD, 14));
        navBar.add(brand);

        CardLayout adminCards = new CardLayout();
        JPanel adminBody = new JPanel(adminCards);
        adminBody.setBackground(WHITE);

        K2639217_ProductPanel productPanel = new K2639217_ProductPanel(
                productRepository, productService, authService);
        K2639217_CategoryPanel categoryPanel = new K2639217_CategoryPanel(
                categoryRepository, categoryService, authService);
        K2639217_InventoryPanel inventoryPanel = new K2639217_InventoryPanel(
                productRepository, inventoryService, productService, authService);
        K2639217_AdminOrderManagementPanel adminOrdersPanel = new K2639217_AdminOrderManagementPanel(
                orderService, invoiceService);
        K2639217_AdminDashboardPanel adminDashboard = new K2639217_AdminDashboardPanel(
                dashboardService,
                sessionManager,
                () -> {
                    adminCards.show(adminBody, "products");
                    productPanel.loadProducts();
                },
                () -> adminCards.show(adminBody, "categories"),
                () -> {
                    adminCards.show(adminBody, "inventory");
                    inventoryPanel.loadInventory();
                },
                () -> {
                    adminCards.show(adminBody, "orders");
                    adminOrdersPanel.reloadOrders();
                },
                () -> {
                    adminCards.show(adminBody, "inventory");
                    inventoryPanel.filterByStockStatus("Low Stock");
                },
                () -> {
                    adminCards.show(adminBody, "orders");
                    adminOrdersPanel.filterByStatus(K2639217_OrderStatus.CONFIRMED);
                }
        );

        adminBody.add(adminDashboard, "overview");
        adminBody.add(productPanel, "products");
        adminBody.add(categoryPanel, "categories");
        adminBody.add(inventoryPanel, "inventory");
        adminBody.add(adminOrdersPanel, "orders");

        JButton homeBtn = navButton("Dashboard");
        homeBtn.addActionListener(e -> {
            adminCards.show(adminBody, "overview");
            adminDashboard.refreshDashboard();
        });

        JButton productsBtn = navButton("Products");
        productsBtn.addActionListener(e -> {
            adminCards.show(adminBody, "products");
            productPanel.loadProducts();
        });

        JButton categoriesBtn = navButton("Categories");
        categoriesBtn.addActionListener(e -> adminCards.show(adminBody, "categories"));

        JButton inventoryBtn = navButton("Inventory");
        inventoryBtn.addActionListener(e -> {
            adminCards.show(adminBody, "inventory");
            inventoryPanel.loadInventory();
        });

        JButton ordersBtn = navButton("Orders");
        ordersBtn.addActionListener(e -> {
            adminCards.show(adminBody, "orders");
            adminOrdersPanel.reloadOrders();
        });

        JButton changePwBtn = navButton("Change Password");
        changePwBtn.addActionListener(e -> showChangePasswordScreen(SCREEN_ADMIN_HOME));

        JButton logoutBtn = navButton("Logout");
        logoutBtn.addActionListener(e -> performLogout());

        navBar.add(homeBtn);
        navBar.add(productsBtn);
        navBar.add(categoriesBtn);
        navBar.add(inventoryBtn);
        navBar.add(ordersBtn);
        navBar.add(changePwBtn);
        navBar.add(logoutBtn);

        adminHomeCard.add(navBar, BorderLayout.NORTH);
        adminHomeCard.add(adminBody, BorderLayout.CENTER);

        contentPanel.add(adminHomeCard, SCREEN_ADMIN_HOME);
        cardLayout.show(contentPanel, SCREEN_ADMIN_HOME);
        adminDashboard.refreshDashboard();
    }

    // -------------------------------------------------------------------------
    // Customer Home & Profile Management (Tasks 6 & 8)
    // -------------------------------------------------------------------------

    public void showCustomerHome() {
        sessionManager.requireCustomer();
        removeProtectedCards();

        K2639217_Customer customer = sessionManager.getCurrentCustomer();
        String fullName = customer != null && customer.getFullName() != null
                ? customer.getFullName() : "Customer";

        customerHomeCard = new JPanel(new BorderLayout());
        customerHomeCard.setBackground(WHITE);

        JPanel navBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        navBar.setBackground(PRIMARY_GREEN);

        JLabel brand = new JLabel("FreshMart Customer  |  " + fullName
                + " (ID: " + sessionManager.getCustomerId() + ")");
        brand.setForeground(WHITE);
        brand.setFont(new Font("Segoe UI", Font.BOLD, 14));
        navBar.add(brand);

        CardLayout customerCards = new CardLayout();
        JPanel customerBody = new JPanel(customerCards);
        customerBody.setBackground(WHITE);

        JButton cartBtn = navButton("Shopping Cart (0)");
        Runnable refreshCartBadge = () -> new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return cartService.getActiveCartUnitCount();
            }

            @Override
            protected void done() {
                try {
                    cartBtn.setText("Shopping Cart (" + get() + ")");
                } catch (Exception ignored) {
                }
            }
        }.execute();

        final K2639217_ShoppingCartPanel[] cartPanelRef = new K2639217_ShoppingCartPanel[1];
        final K2639217_CheckoutPanel[] checkoutPanelRef = new K2639217_CheckoutPanel[1];
        K2639217_ProductCataloguePanel cataloguePanel = new K2639217_ProductCataloguePanel(
                productService,
                cartService,
                () -> {
                    customerCards.show(customerBody, "cart");
                    cartPanelRef[0].refreshCart();
                },
                refreshCartBadge
        );
        cartPanelRef[0] = new K2639217_ShoppingCartPanel(
                cartService,
                sessionManager,
                () -> {
                    customerCards.show(customerBody, "browse");
                    cataloguePanel.reloadCatalogue();
                },
                refreshCartBadge,
                null,
                null,
                () -> {
                    customerCards.show(customerBody, "checkout");
                    checkoutPanelRef[0].loadCheckout();
                }
        );
        checkoutPanelRef[0] = new K2639217_CheckoutPanel(
                orderService,
                invoiceService,
                cartService,
                authService,
                sessionManager,
                () -> {
                    customerCards.show(customerBody, "cart");
                    cartPanelRef[0].refreshCart();
                },
                () -> {
                    customerCards.show(customerBody, "browse");
                    cataloguePanel.reloadCatalogue();
                },
                refreshCartBadge
        );

        K2639217_CustomerOrderHistoryPanel myOrdersPanel = new K2639217_CustomerOrderHistoryPanel(
                orderService, invoiceService);
        K2639217_CustomerDashboardPanel customerDashboard = new K2639217_CustomerDashboardPanel(
                dashboardService,
                orderService,
                invoiceService,
                sessionManager,
                () -> {
                    customerCards.show(customerBody, "browse");
                    cataloguePanel.reloadCatalogue();
                },
                () -> {
                    customerCards.show(customerBody, "cart");
                    cartPanelRef[0].refreshCart();
                },
                () -> {
                    customerCards.show(customerBody, "my_orders");
                    myOrdersPanel.reloadOrders();
                },
                this::showCustomerProfileScreen
        );

        customerBody.add(customerDashboard, "overview");
        customerBody.add(cataloguePanel, "browse");
        customerBody.add(cartPanelRef[0], "cart");
        customerBody.add(checkoutPanelRef[0], "checkout");
        customerBody.add(myOrdersPanel, "my_orders");

        JButton homeBtn = navButton("Dashboard");
        homeBtn.addActionListener(e -> {
            customerCards.show(customerBody, "overview");
            customerDashboard.refreshDashboard();
        });

        JButton browseBtn = navButton("Browse Products");
        browseBtn.addActionListener(e -> {
            customerCards.show(customerBody, "browse");
            cataloguePanel.reloadCatalogue();
        });

        cartBtn.addActionListener(e -> {
            customerCards.show(customerBody, "cart");
            cartPanelRef[0].refreshCart();
        });

        JButton myOrdersBtn = navButton("My Orders");
        myOrdersBtn.addActionListener(e -> {
            customerCards.show(customerBody, "my_orders");
            myOrdersPanel.reloadOrders();
        });

        JButton profileBtn = navButton("My Profile");
        profileBtn.addActionListener(e -> showCustomerProfileScreen());

        JButton changePwBtn = navButton("Change Password");
        changePwBtn.addActionListener(e -> showChangePasswordScreen(SCREEN_CUSTOMER_HOME));

        JButton logoutBtn = navButton("Logout");
        logoutBtn.addActionListener(e -> performLogout());

        navBar.add(homeBtn);
        navBar.add(browseBtn);
        navBar.add(cartBtn);
        navBar.add(myOrdersBtn);
        navBar.add(profileBtn);
        navBar.add(changePwBtn);
        navBar.add(logoutBtn);

        customerHomeCard.add(navBar, BorderLayout.NORTH);
        customerHomeCard.add(customerBody, BorderLayout.CENTER);

        contentPanel.add(customerHomeCard, SCREEN_CUSTOMER_HOME);
        cardLayout.show(contentPanel, SCREEN_CUSTOMER_HOME);
        refreshCartBadge.run();
        customerDashboard.refreshDashboard();
    }

    private void showCustomerProfileScreen() {
        sessionManager.requireCustomer();
        if (profileCard != null) {
            contentPanel.remove(profileCard);
        }

        profileCard = new JPanel(new GridBagLayout());
        profileCard.setBackground(BG_LIGHT);

        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5E7EB)),
                BorderFactory.createEmptyBorder(24, 32, 24, 32)));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridwidth = 2;
        gbc.gridx = 0;

        JLabel title = new JLabel("My Profile", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(PRIMARY_GREEN);
        gbc.gridy = 0;
        card.add(title, gbc);

        gbc.gridwidth = 1;
        JTextField custIdField = new JTextField(String.valueOf(sessionManager.getCustomerId()), 22);
        custIdField.setEditable(false);
        JTextField fullNameField = new JTextField(22);
        JTextField contactField = new JTextField(22);
        JTextField addressField = new JTextField(22);
        JTextField nicField = new JTextField(22);
        JTextField emailField = new JTextField(22);
        JPasswordField currentPwField = new JPasswordField(22);

        addFormRow(card, gbc, 1, "Customer ID (Read-Only):", custIdField);
        addFormRow(card, gbc, 2, "Full Name:", fullNameField);
        addFormRow(card, gbc, 3, "Contact Number:", contactField);
        addFormRow(card, gbc, 4, "Delivery Address:", addressField);
        addFormRow(card, gbc, 5, "NIC:", nicField);
        addFormRow(card, gbc, 6, "Email:", emailField);
        addFormRow(card, gbc, 7, "Current Password (for NIC/Email change):", currentPwField);

        JLabel statusLabel = new JLabel(" ", SwingConstants.CENTER);
        statusLabel.setForeground(ERROR_RED);
        gbc.gridx = 0;
        gbc.gridy = 8;
        gbc.gridwidth = 2;
        card.add(statusLabel, gbc);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnRow.setBackground(WHITE);
        JButton saveBtn = primaryButton("Save Changes");
        JButton cancelBtn = secondaryButton("Cancel");
        JButton backBtn = secondaryButton("Back");

        saveBtn.addActionListener(e -> {
            saveBtn.setEnabled(false);
            statusLabel.setText(" ");
            String curPw = new String(currentPwField.getPassword());
            new SwingWorker<K2639217_Customer, Void>() {
                @Override
                protected K2639217_Customer doInBackground() throws Exception {
                    return authService.updateOwnProfile(
                            fullNameField.getText(),
                            contactField.getText(),
                            addressField.getText(),
                            nicField.getText(),
                            emailField.getText(),
                            curPw.isEmpty() ? null : curPw);
                }

                @Override
                protected void done() {
                    saveBtn.setEnabled(true);
                    currentPwField.setText("");
                    try {
                        K2639217_Customer updated = get();
                        fullNameField.setText(updated.getFullName());
                        contactField.setText(updated.getContactNumber());
                        addressField.setText(updated.getDefaultDeliveryAddress());
                        nicField.setText(updated.getNic());
                        emailField.setText(updated.getEmail());
                        JOptionPane.showMessageDialog(mainFrame, "Profile updated successfully.",
                                "Success", JOptionPane.INFORMATION_MESSAGE);
                    } catch (Exception ex) {
                        statusLabel.setText("Update failed: " + unwrapMessage(ex));
                    }
                }
            }.execute();
        });

        Runnable loadProfile = () -> new SwingWorker<K2639217_Customer, Void>() {
            @Override
            protected K2639217_Customer doInBackground() throws Exception {
                return authService.getOwnProfile();
            }

            @Override
            protected void done() {
                try {
                    K2639217_Customer c = get();
                    if (c != null) {
                        custIdField.setText(String.valueOf(c.getCustomerId()));
                        fullNameField.setText(c.getFullName());
                        contactField.setText(c.getContactNumber());
                        addressField.setText(c.getDefaultDeliveryAddress());
                        nicField.setText(c.getNic());
                        emailField.setText(c.getEmail());
                    }
                } catch (Exception ex) {
                    statusLabel.setText("Could not load profile: " + unwrapMessage(ex));
                }
            }
        }.execute();

        cancelBtn.addActionListener(e -> loadProfile.run());
        backBtn.addActionListener(e -> showCustomerHome());

        btnRow.add(saveBtn);
        btnRow.add(cancelBtn);
        btnRow.add(backBtn);
        gbc.gridy = 9;
        card.add(btnRow, gbc);

        profileCard.add(card);
        contentPanel.add(profileCard, SCREEN_PROFILE);
        cardLayout.show(contentPanel, SCREEN_PROFILE);
        loadProfile.run();
    }

    // -------------------------------------------------------------------------
    // Guest Access (Task 7)
    // -------------------------------------------------------------------------

    public void enterGuestMode() {
        authService.startGuestSession();
        removeProtectedCards();

        guestHomeCard = new JPanel(new BorderLayout());
        guestHomeCard.setBackground(WHITE);

        JPanel navBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        navBar.setBackground(PRIMARY_GREEN);
        JLabel title = new JLabel("FreshMart Guest Mode (In-Memory Session)");
        title.setForeground(WHITE);
        title.setFont(new Font("Segoe UI", Font.BOLD, 14));
        navBar.add(title);

        CardLayout guestCards = new CardLayout();
        JPanel guestBody = new JPanel(guestCards);
        guestBody.setBackground(WHITE);

        JButton cartBtn = navButton("Shopping Cart (" + cartService.getGuestCartUnitCount() + ")");
        Runnable refreshGuestBadge = () -> cartBtn.setText(
                "Shopping Cart (" + cartService.getGuestCartUnitCount() + ")");

        final K2639217_ShoppingCartPanel[] guestCartRef = new K2639217_ShoppingCartPanel[1];
        K2639217_ProductCataloguePanel cataloguePanel = new K2639217_ProductCataloguePanel(
                productService,
                cartService,
                () -> {
                    guestCards.show(guestBody, "cart");
                    guestCartRef[0].refreshCart();
                },
                refreshGuestBadge
        );
        guestCartRef[0] = new K2639217_ShoppingCartPanel(
                cartService,
                sessionManager,
                () -> {
                    guestCards.show(guestBody, "browse");
                    cataloguePanel.reloadCatalogue();
                },
                refreshGuestBadge,
                () -> transitionFromGuestPreservingCart(SCREEN_LOGIN),
                () -> transitionFromGuestPreservingCart(SCREEN_REGISTER)
        );

        K2639217_GuestDashboardPanel guestDashboard = new K2639217_GuestDashboardPanel(
                dashboardService,
                cartService,
                sessionManager,
                () -> {
                    guestCards.show(guestBody, "browse");
                    cataloguePanel.reloadCatalogue();
                },
                () -> {
                    guestCards.show(guestBody, "cart");
                    guestCartRef[0].refreshCart();
                },
                () -> transitionFromGuestPreservingCart(SCREEN_LOGIN),
                () -> transitionFromGuestPreservingCart(SCREEN_REGISTER),
                () -> exitGuestMode(SCREEN_LOGIN)
        );

        guestBody.add(guestDashboard, "overview");
        guestBody.add(cataloguePanel, "browse");
        guestBody.add(guestCartRef[0], "cart");

        JButton homeBtn = navButton("Dashboard");
        homeBtn.addActionListener(e -> {
            guestCards.show(guestBody, "overview");
            guestDashboard.refreshDashboard();
        });

        JButton browseBtn = navButton("Browse Products");
        browseBtn.addActionListener(e -> {
            guestCards.show(guestBody, "browse");
            cataloguePanel.reloadCatalogue();
        });

        cartBtn.addActionListener(e -> {
            guestCards.show(guestBody, "cart");
            guestCartRef[0].refreshCart();
        });

        JButton signInBtn = navButton("Sign In");
        signInBtn.addActionListener(e -> transitionFromGuestPreservingCart(SCREEN_LOGIN));

        JButton registerBtn = navButton("Create Account");
        registerBtn.addActionListener(e -> transitionFromGuestPreservingCart(SCREEN_REGISTER));

        JButton exitBtn = navButton("Exit Guest Mode");
        exitBtn.addActionListener(e -> exitGuestMode(SCREEN_LOGIN));

        navBar.add(homeBtn);
        navBar.add(browseBtn);
        navBar.add(cartBtn);
        navBar.add(signInBtn);
        navBar.add(registerBtn);
        navBar.add(exitBtn);

        guestHomeCard.add(navBar, BorderLayout.NORTH);
        guestHomeCard.add(guestBody, BorderLayout.CENTER);
        contentPanel.add(guestHomeCard, SCREEN_GUEST_HOME);
        cardLayout.show(contentPanel, SCREEN_GUEST_HOME);
        guestDashboard.refreshDashboard();
    }

    private void transitionFromGuestPreservingCart(String targetScreen) {
        authService.logout();
        removeProtectedCards();
        cardLayout.show(contentPanel, targetScreen);
    }

    private void exitGuestMode(String targetScreen) {
        authService.logout();
        cartService.clearGuestCart();
        removeProtectedCards();
        cardLayout.show(contentPanel, targetScreen);
    }

    // -------------------------------------------------------------------------
    // Change Password & Logout (Task 9)
    // -------------------------------------------------------------------------

    private void showChangePasswordScreen(String returnScreen) {
        if (sessionManager.isGuest()) {
            throw new SecurityException("Guests cannot change passwords.");
        }
        if (changePasswordCard != null) {
            contentPanel.remove(changePasswordCard);
        }

        changePasswordCard = new JPanel(new GridBagLayout());
        changePasswordCard.setBackground(BG_LIGHT);

        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5E7EB)),
                BorderFactory.createEmptyBorder(24, 32, 24, 32)));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridwidth = 2;
        gbc.gridx = 0;

        JLabel title = new JLabel("Change Password", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(PRIMARY_GREEN);
        gbc.gridy = 0;
        card.add(title, gbc);

        gbc.gridwidth = 1;
        JPasswordField curField = new JPasswordField(20);
        JPasswordField newField = new JPasswordField(20);
        JPasswordField confirmField = new JPasswordField(20);

        addFormRow(card, gbc, 1, "Current Password:", curField);
        addFormRow(card, gbc, 2, "New Password:", newField);
        addFormRow(card, gbc, 3, "Confirm New Password:", confirmField);

        JLabel errLabel = new JLabel(" ", SwingConstants.CENTER);
        errLabel.setForeground(ERROR_RED);
        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.gridwidth = 2;
        card.add(errLabel, gbc);

        JButton saveBtn = primaryButton("Update Password");
        saveBtn.addActionListener(e -> {
            String cur = new String(curField.getPassword());
            String nw = new String(newField.getPassword());
            String cfm = new String(confirmField.getPassword());
            saveBtn.setEnabled(false);
            errLabel.setText(" ");

            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return authService.changePassword(sessionManager.getUserId(), cur, nw, cfm);
                }

                @Override
                protected void done() {
                    saveBtn.setEnabled(true);
                    curField.setText("");
                    newField.setText("");
                    confirmField.setText("");
                    try {
                        if (Boolean.TRUE.equals(get())) {
                            JOptionPane.showMessageDialog(mainFrame, "Password updated successfully.",
                                    "Success", JOptionPane.INFORMATION_MESSAGE);
                            cardLayout.show(contentPanel, returnScreen);
                        } else {
                            errLabel.setText("Password change failed. Check current password and strength rules.");
                        }
                    } catch (Exception ex) {
                        errLabel.setText("Error: " + unwrapMessage(ex));
                    }
                }
            }.execute();
        });

        JButton backBtn = secondaryButton("Back");
        backBtn.addActionListener(e -> cardLayout.show(contentPanel, returnScreen));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.setBackground(WHITE);
        btns.add(saveBtn);
        btns.add(backBtn);
        gbc.gridy = 5;
        card.add(btns, gbc);

        changePasswordCard.add(card);
        contentPanel.add(changePasswordCard, SCREEN_CHANGE_PASSWORD);
        cardLayout.show(contentPanel, SCREEN_CHANGE_PASSWORD);
    }

    public void performLogout() {
        authService.logout();
        cartService.clearGuestCart();
        removeProtectedCards();
        if (loginPasswordField != null) {
            loginPasswordField.setText("");
        }
        if (loginIdentifierField != null && rememberMeBox != null && !rememberMeBox.isSelected()) {
            loginIdentifierField.setText("");
        }
        if (cardLayout != null && contentPanel != null) {
            cardLayout.show(contentPanel, SCREEN_LOGIN);
        }
    }

    private void removeProtectedCards() {
        for (JPanel panel : new JPanel[]{adminHomeCard, customerHomeCard, guestHomeCard, profileCard, changePasswordCard}) {
            if (panel != null && contentPanel != null) {
                contentPanel.remove(panel);
            }
        }
        adminHomeCard = null;
        customerHomeCard = null;
        guestHomeCard = null;
        profileCard = null;
        changePasswordCard = null;
    }

    // -------------------------------------------------------------------------
    // UI Helpers
    // -------------------------------------------------------------------------

    private static JLabel styledLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UI_FONT);
        label.setForeground(TEXT_PRIMARY);
        return label;
    }

    private static void addFormRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        panel.add(styledLabel(label), gbc);
        gbc.gridx = 1;
        field.setFont(UI_FONT);
        panel.add(field, gbc);
    }

    private static JButton primaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btn.setBackground(PRIMARY_GREEN);
        btn.setForeground(WHITE);
        btn.setFocusPainted(false);
        return btn;
    }

    private static JButton secondaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(UI_FONT);
        btn.setBackground(new Color(0xE5E7EB));
        btn.setForeground(TEXT_PRIMARY);
        btn.setFocusPainted(false);
        return btn;
    }

    private static JButton navButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btn.setBackground(DARK_GREEN);
        btn.setForeground(WHITE);
        btn.setFocusPainted(false);
        return btn;
    }

    private static String unwrapMessage(Exception ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }
}
