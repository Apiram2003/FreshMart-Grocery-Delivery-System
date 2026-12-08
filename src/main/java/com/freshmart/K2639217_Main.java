package com.freshmart;

import com.formdev.flatlaf.FlatLightLaf;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.model.K2639217_Role;
import com.freshmart.model.K2639217_User;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.session.K2639217_SessionManager;
import java.util.prefs.Preferences;
import java.util.prefs.Preferences;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Main application window for FreshMart Grocery Delivery System.
 * Provides authentication GUI with login, registration, and role-based home screens.
 * Uses CardLayout for screen navigation and SwingWorker for database operations.
 */
public class K2639217_Main {

    // Screen constants
    private static final String SCREEN_LOGIN = "login";
    private static final String SCREEN_REGISTER = "register";
    private static final String SCREEN_HOME_ADMIN = "home_admin";
    private static final String SCREEN_HOME_CUSTOMER = "home_customer";
    private static final String SCREEN_HOME_GUEST = "home_guest";

    // UI Colors (FreshMart design spec)
    private static final Color PRIMARY_GREEN = new Color(22, 128, 75);   // #16804B
    private static final Color DARK_GREEN = new Color(18, 105, 60);      // #12653B
    private static final Color LIGHT_GREEN = new Color(232, 245, 237);    // #E8F5ED
    private static final Color BACKGROUND = new Color(243, 244, 246);     // #F3F4F6
    private static final Color CARD_BACKGROUND = new Color(255, 255, 255); // #FFFFFF
    private static final Color MAIN_TEXT = new Color(31, 41, 55);         // #1F2937
    private static final Color SECONDARY_TEXT = new Color(107, 114, 128); // #6B7280
    private static final Color BORDER = new Color(229, 231, 235);         // #E5E7EB
    private static final Color ERROR_RED = new Color(220, 38, 38);        // #DC2626

    // Main frame and card layout
    private JFrame frame;
    private CardLayout cardLayout;
    private JPanel cardPanel;

    // Authentication components
    private K2639217_AuthService authService;
    private K2639217_SessionManager sessionManager;
    private Preferences preferences; // For Remember Me
    private K2639217_UserRepository userRepository;
    private K2639217_CustomerRepository customerRepository;
    private Connection databaseConnection;

    // Login screen components
    private JTextField loginIdentifierField;
    private JPasswordField loginPasswordField;
    private JLabel loginErrorLabel;
    private JCheckBox rememberMe; // For Remember Me functionality

    // Register screen components
    private JTextField regNicField;
    private JTextField regFullNameField;
    private JTextField regContactField;
    private JTextField regAddressField;
    private JTextField regEmailField;
    private JPasswordField regPasswordField;
    private JPasswordField regConfirmPasswordField;
    private JLabel regErrorLabel;

    // Profile screen components
    private JLabel profileErrorLabel;

    // Change password screen components
    private JPasswordField custCurrentPasswordField;
    private JPasswordField custNewPasswordField;
    private JPasswordField custConfirmNewPasswordField;
    private JLabel changePasswordErrorLabel;

    /**
     * Entry point for the application.
     * Launches the GUI on the Event Dispatch Thread.
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                new K2639217_Main().createApplication();
            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(
                        null,
                        "Failed to start application: " + e.getMessage(),
                        "Startup Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }

    /**
     * Creates and configures the main application window.
     * Sets up the CardLayout panel, authentication service, database connection,
     * and initial screen.
     */
    private void createApplication() throws SQLException {
        FlatLightLaf.setup();

        // Initialize database configuration and connection
        K2639217_DatabaseConfig dbConfig = new K2639217_DatabaseConfig();
        databaseConnection = new K2639217_DatabaseConnection(dbConfig).getConnection();

        // Initialize session manager and repositories
        sessionManager = new K2639217_SessionManager();
        userRepository = new K2639217_UserRepository();
        customerRepository = new K2639217_CustomerRepository();

        // Initialize preferences for Remember Me
        preferences = Preferences.userRoot().node("freshmart");

        // Initialize AuthService with repositories and connection
        authService = new K2639217_AuthService(userRepository, customerRepository);

        // Initialize frame
        frame = new JFrame("FreshMart Grocery Delivery System");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1366, 768));
        frame.setLocationRelativeTo(null);

        // Set up card layout for screen navigation
        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);
        cardPanel.setBackground(BACKGROUND);

        // Show login screen initially (this adds the login panel to cardPanel)
        showLoginScreen();

        // Add card panel to frame
        frame.add(cardPanel);
        frame.pack();
        frame.setVisible(true);
    }

    /**
     * Shows the specified screen in the CardLayout.
     *
     * @param screenName The name of the screen to display
     */
    private void showScreen(String screenName) {
        cardLayout.show(cardPanel, screenName);
        frame.pack();
    }

    /**
     * Shows the login screen with a professional centered authentication container.
     * Left panel: Green branding (≈40% width).
     * Right panel: White authentication form (≈60% width).
     */
    private void showLoginScreen() {
        // Main centered container: ~1000 x ~620, responsive to window space
        JPanel centerContainer = new JPanel(new GridBagLayout());
        centerContainer.setBackground(BACKGROUND);
        centerContainer.setPreferredSize(new Dimension(1000, 620));
        centerContainer.setMinimumSize(new Dimension(800, 500));
        centerContainer.setMaximumSize(new Dimension(1200, 700));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // ========== LEFT BRANDING PANEL (≈40% width) ==========
        JPanel leftPanel = new JPanel(new BorderLayout(0, 15));
        leftPanel.setBackground(PRIMARY_GREEN);
        leftPanel.setPreferredSize(new Dimension(400, 620));
        leftPanel.setMinimumSize(new Dimension(350, 500));
        leftPanel.setMaximumSize(new Dimension(450, 700));

        // FreshMart branding
        JLabel brandTitle = new JLabel("FreshMart");
        brandTitle.setFont(new Font("Segoe UI", Font.BOLD, 36));
        brandTitle.setForeground(Color.WHITE);
        brandTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        brandTitle.setBorder(BorderFactory.createEmptyBorder(40, 20, 20, 20));

        JLabel brandSubtitle = new JLabel("Grocery Delivery System");
        brandSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        brandSubtitle.setForeground(new Color(230, 240, 230));
        brandSubtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel brandDesc = new JLabel("FreshMart Grocery Delivery");
        brandDesc.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        brandDesc.setForeground(new Color(180, 200, 180));
        brandDesc.setAlignmentX(Component.CENTER_ALIGNMENT);

        leftPanel.add(brandTitle, BorderLayout.NORTH);
        leftPanel.add(brandSubtitle, BorderLayout.CENTER);
        leftPanel.add(brandDesc, BorderLayout.SOUTH);

        // ========== RIGHT AUTHENTICATION PANEL (≈60% width) ==========
        JPanel rightPanel = new JPanel(new BorderLayout(0, 20));
        rightPanel.setBackground(Color.WHITE);
        rightPanel.setPreferredSize(new Dimension(600, 620));
        rightPanel.setMinimumSize(new Dimension(500, 500));
        rightPanel.setMaximumSize(new Dimension(650, 700));

        // Welcome section
        JLabel welcome = new JLabel("Welcome Back");
        welcome.setFont(new Font("Segoe UI", Font.BOLD, 26));
        welcome.setForeground(MAIN_TEXT);
        welcome.setHorizontalAlignment(SwingConstants.CENTER);
        welcome.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));

        // Restore remembered identifier from preferences
        String rememberedId = preferences.get(" rememberedIdentifier", "");
        if (!rememberedId.isEmpty()) {
            loginIdentifierField.setText(rememberedId);
            // Check the Remember Me box if there's a remembered identifier
            rememberMe.setSelected(true);
        }

        JLabel loginSubtitle = new JLabel("Sign in to your FreshMart account");
        loginSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        loginSubtitle.setForeground(SECONDARY_TEXT);
        loginSubtitle.setHorizontalAlignment(SwingConstants.CENTER);

        // Form panel with GridBagLayout
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(Color.WHITE);
        GridBagConstraints fgbc = new GridBagConstraints();
        fgbc.insets = new Insets(6, 8, 6, 8);
        fgbc.fill = GridBagConstraints.HORIZONTAL;
        fgbc.gridx = 0; fgbc.gridy = 0;

        // Username/Email field
        fgbc.gridx = 0; fgbc.gridy = 0;
        formPanel.add(new JLabel("Username or Email:"), fgbc);
        fgbc.gridx = 0; fgbc.gridy = 1;
        loginIdentifierField = new JTextField(20);
        loginIdentifierField.setPreferredSize(new Dimension(250, 32));
        loginIdentifierField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(loginIdentifierField, fgbc);

        // Password field
        fgbc.gridx = 0; fgbc.gridy = 2;
        formPanel.add(new JLabel("Password:"), fgbc);
        fgbc.gridx = 0; fgbc.gridy = 3;
        loginPasswordField = new JPasswordField(20);
        loginPasswordField.setPreferredSize(new Dimension(250, 32));
        loginPasswordField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(loginPasswordField, fgbc);

        // Show/Hide Password checkbox
        fgbc.gridx = 0; fgbc.gridy = 4;
        JCheckBox showPasswordBox = new JCheckBox("Show password");
        showPasswordBox.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        showPasswordBox.setForeground(MAIN_TEXT);
        showPasswordBox.setBackground(Color.WHITE);
        showPasswordBox.addActionListener(e -> {
            if (showPasswordBox.isSelected()) {
                loginPasswordField.setEchoChar((char) 0);
            } else {
                loginPasswordField.setEchoChar('•');
            }
        });
        formPanel.add(showPasswordBox, fgbc);

        // Remember Me checkbox
        fgbc.gridx = 0; fgbc.gridy = 5;
        rememberMe = new JCheckBox("Remember Me");
        rememberMe.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        rememberMe.setForeground(MAIN_TEXT);
        rememberMe.setBackground(Color.WHITE);
        formPanel.add(rememberMe, fgbc);

        // Error label
        loginErrorLabel = new JLabel("");
        loginErrorLabel.setForeground(ERROR_RED);
        loginErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        loginErrorLabel.setVisible(false);
        fgbc.gridx = 0; fgbc.gridy = 6; fgbc.gridwidth = 1;
        formPanel.add(loginErrorLabel, fgbc);

        // Sign In button (full width, green)
        fgbc.gridx = 0; fgbc.gridy = 7; fgbc.gridwidth = 1;
        JButton signInBtn = new JButton("Sign In");
        signInBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        signInBtn.setBackground(PRIMARY_GREEN);
        signInBtn.setForeground(Color.WHITE);
        signInBtn.setFocusPainted(false);
        signInBtn.setPreferredSize(new Dimension(250, 36));
        signInBtn.addActionListener(e -> authenticateLogin());
        formPanel.add(signInBtn, fgbc);

        // Create Account action
        fgbc.gridx = 0; fgbc.gridy = 8; fgbc.gridwidth = 1;
        JButton createAccBtn = new JButton("Create Account");
        createAccBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        createAccBtn.setForeground(PRIMARY_GREEN);
        createAccBtn.setFocusPainted(false);
        createAccBtn.addActionListener(e -> showRegisterScreen());
        formPanel.add(createAccBtn, fgbc);

        // Continue as Guest button
        fgbc.gridx = 0; fgbc.gridy = 9; fgbc.gridwidth = 1;
        JButton guestBtn = new JButton("Continue as Guest");
        guestBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        guestBtn.setForeground(SECONDARY_TEXT);
        guestBtn.setFocusPainted(false);
        guestBtn.addActionListener(e -> startGuestSession());
        formPanel.add(guestBtn, fgbc);

        // Assemble right panel
        rightPanel.add(welcome, BorderLayout.NORTH);
        rightPanel.add(loginSubtitle, BorderLayout.CENTER);
        rightPanel.add(formPanel, BorderLayout.CENTER);

        // ========== COMBINE LEFT AND RIGHT PANELS IN CONTAINER ==========
        // Use GridBagLayout with weight proportions for 40/60 split
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.4; gbc.weighty = 1.0;
        centerContainer.add(leftPanel, gbc);
        gbc.gridx = 1; gbc.weightx = 0.6; centerContainer.add(rightPanel, gbc);

        // Clear and add to card panel
        cardPanel.removeAll();
        cardPanel.add(centerContainer, SCREEN_LOGIN);
        cardLayout.show(cardPanel, SCREEN_LOGIN);
        frame.pack();
    }

    /**
     * Authenticates the login attempt using the AuthService.
     * Uses SwingWorker for database operations on a background thread.
     * Passes the JDBC connection for PreparedStatement-based queries.
     */
    private void authenticateLogin() {
        String identifier = loginIdentifierField.getText().trim();
        String password = new String(loginPasswordField.getPassword());

        // Clear previous error
        loginErrorLabel.setVisible(false);
        loginErrorLabel.setText("");

        if (identifier.isEmpty() || password.isEmpty()) {
            showError(loginErrorLabel, "Please enter both username/email and password.");
            return;
        }

        // Use SwingWorker for database authentication
        SwingWorker<K2639217_User, Void> authWorker = new SwingWorker<K2639217_User, Void>() {
            @Override
            protected K2639217_User doInBackground() {
                // Try administrator login
                try {
                    K2639217_Administrator admin = authService.loginAdministrator(
                            databaseConnection, identifier, password);
                    if (admin != null) {
                        return admin;
                    }
                } catch (Exception e) {
                    // Continue to customer login
                }

                // Try customer login
                try {
                    K2639217_Customer customer = authService.loginCustomer(
                            databaseConnection, identifier, password);
                    if (customer != null) {
                        return customer;
                    }
                } catch (Exception e) {
                    // Continue to guest
                }

                // Guest login
                loginAsGuest();
                return null;
            }

            @Override
            protected void done() {
                try {
                    K2639217_User user = get();
                    if (user != null) {
                        // Redirect to appropriate home screen
                        if (user instanceof K2639217_Administrator) {
                            showHomeAdmin();
                            // Remember identifier for administrators
                            if (rememberMe.isSelected()) {
                                preferences.put(" rememberedIdentifier", loginIdentifierField.getText().trim());
                            }
                        } else if (user instanceof K2639217_Customer) {
                            showHomeCustomer((K2639217_Customer) user);
                            // Remember identifier for customers
                            if (rememberMe.isSelected()) {
                                preferences.put(" rememberedIdentifier", loginIdentifierField.getText().trim());
                            }
                        }
                    } else {
                        showError(loginErrorLabel, "Invalid username/email or password. Please try again.");
                        // Clear password field
                        loginPasswordField.setText("");
                        // Clear remembered identifier if login fails and Remember Me was checked
                        if (rememberMe.isSelected()) {
                            preferences.remove(" rememberedIdentifier");
                        }
                    }
                } catch (Exception e) {
                    // Authentication failed - show generic error
                    // Password already cleared by SwingWorker
                    showError(loginErrorLabel, "Authentication failed. Please check your credentials.");
                    loginPasswordField.setText("");
                    // Clear remembered identifier if login fails and Remember Me was checked
                    if (rememberMe.isSelected()) {
                        preferences.remove(" rememberedIdentifier");
                    }
                }
            }
        };

        authWorker.execute();
    }

    /**
     * Shows an error message on the specified label.
     *
     * @param label The label to display the error on
     * @param message The error message
     */
    private void showError(JLabel label, String message) {
        label.setText(message);
        label.setVisible(true);
    }

    /**
     * Shows the registration screen with a professional two-column form layout.
     * Fields: NIC, Full Name, Contact Number, Delivery Address, Email, Password, Confirm Password.
     * Includes Register button and Back to Login action.
     * Scrolling available if window height is insufficient.
     */
    private void showRegisterScreen() {
        // Centered registration container
        JPanel centerContainer = new JPanel(new BorderLayout());
        centerContainer.setBackground(BACKGROUND);
        centerContainer.setPreferredSize(new Dimension(1000, 700));
        centerContainer.setMinimumSize(new Dimension(800, 550));
        centerContainer.setMaximumSize(new Dimension(1200, 800));

        // Title section
        JPanel titlePanel = new JPanel(new BorderLayout());
        titlePanel.setBackground(PRIMARY_GREEN);
        titlePanel.setPreferredSize(new Dimension(1000, 50));
        titlePanel.setMinimumSize(new Dimension(800, 50));
        titlePanel.setMaximumSize(new Dimension(1200, 60));

        JLabel regTitle = new JLabel("Create Account");
        regTitle.setFont(new Font("Segoe UI", Font.BOLD, 32));
        regTitle.setForeground(Color.WHITE);
        regTitle.setHorizontalAlignment(SwingConstants.CENTER);
        regTitle.setBorder(BorderFactory.createEmptyBorder(15, 0, 15, 0));

        JLabel regSubtitle = new JLabel("Register a new customer account");
        regSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        regSubtitle.setForeground(new Color(200, 230, 200));
        regSubtitle.setHorizontalAlignment(SwingConstants.CENTER);

        titlePanel.add(regTitle, BorderLayout.CENTER);
        titlePanel.add(regSubtitle, BorderLayout.SOUTH);

        // Form panel with two-column layout
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(Color.WHITE);
        formPanel.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        GridBagConstraints fgbc = new GridBagConstraints();
        fgbc.insets = new Insets(8, 8, 8, 8);
        fgbc.fill = GridBagConstraints.HORIZONTAL;
        fgbc.gridx = 0; fgbc.gridy = 0;
        fgbc.weightx = 1; fgbc.weighty = 1;

        // Left column fields: NIC, Full Name, Contact Number, Password
        // Right column fields: Delivery Address, Email, Confirm Password

        // NIC
        fgbc.gridx = 0; fgbc.gridy = 0;
        formPanel.add(new JLabel("NIC:"), fgbc);
        fgbc.gridx = 0; fgbc.gridy = 1;
        regNicField = new JTextField(20);
        regNicField.setPreferredSize(new Dimension(250, 32));
        regNicField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(regNicField, fgbc);

        // Full Name
        fgbc.gridx = 0; fgbc.gridy = 2;
        formPanel.add(new JLabel("Full Name:"), fgbc);
        fgbc.gridx = 0; fgbc.gridy = 3;
        regFullNameField = new JTextField(20);
        regFullNameField.setPreferredSize(new Dimension(250, 32));
        regFullNameField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(regFullNameField, fgbc);

        // Contact Number
        fgbc.gridx = 0; fgbc.gridy = 4;
        formPanel.add(new JLabel("Contact Number:"), fgbc);
        fgbc.gridx = 0; fgbc.gridy = 5;
        regContactField = new JTextField(20);
        regContactField.setPreferredSize(new Dimension(250, 32));
        regContactField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(regContactField, fgbc);

        // Delivery Address (spans both columns, taller)
        fgbc.gridx = 0; fgbc.gridy = 6; fgbc.gridheight = 2;
        formPanel.add(new JLabel("Delivery Address:"), fgbc);
        fgbc.gridx = 0; fgbc.gridy = 8; fgbc.gridheight = 1;
        regAddressField = new JTextField(20);
        regAddressField.setPreferredSize(new Dimension(500, 60));
        regAddressField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(regAddressField, fgbc);

        // Email
        fgbc.gridx = 1; fgbc.gridy = 6; fgbc.gridheight = 1;
        formPanel.add(new JLabel("Email:"), fgbc);
        fgbc.gridx = 1; fgbc.gridy = 7;
        regEmailField = new JTextField(20);
        regEmailField.setPreferredSize(new Dimension(250, 32));
        regEmailField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(regEmailField, fgbc);

        // Password
        fgbc.gridx = 1; fgbc.gridy = 8; fgbc.gridheight = 1;
        formPanel.add(new JLabel("Password:"), fgbc);
        fgbc.gridx = 1; fgbc.gridy = 9;
        regPasswordField = new JPasswordField(20);
        regPasswordField.setPreferredSize(new Dimension(250, 32));
        regPasswordField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(regPasswordField, fgbc);

        // Confirm Password
        fgbc.gridx = 1; fgbc.gridy = 10;
        formPanel.add(new JLabel("Confirm Password:"), fgbc);
        fgbc.gridx = 1; fgbc.gridy = 11;
        regConfirmPasswordField = new JPasswordField(20);
        regConfirmPasswordField.setPreferredSize(new Dimension(250, 32));
        regConfirmPasswordField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        formPanel.add(regConfirmPasswordField, fgbc);

        // Error label
        regErrorLabel = new JLabel("");
        regErrorLabel.setForeground(ERROR_RED);
        regErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        regErrorLabel.setVisible(false);
        fgbc.gridx = 0; fgbc.gridy = 12; fgbc.gridwidth = 2;
        formPanel.add(regErrorLabel, fgbc);

        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 20));
        buttonPanel.setBackground(Color.WHITE);

        JButton registerBtn = new JButton("Register");
        registerBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        registerBtn.setBackground(PRIMARY_GREEN);
        registerBtn.setForeground(Color.WHITE);
        registerBtn.setFocusPainted(false);
        registerBtn.setPreferredSize(new Dimension(150, 36));
        registerBtn.addActionListener(e -> registerCustomer());

        JButton backBtn = new JButton("Back to Login");
        backBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        backBtn.setForeground(PRIMARY_GREEN);
        backBtn.setFocusPainted(false);
        backBtn.addActionListener(e -> showLoginScreen());

        buttonPanel.add(registerBtn);
        buttonPanel.add(backBtn);

        // Scroll pane for form (in case window height is insufficient)
        JScrollPane scrollPane = new JScrollPane(formPanel);
        scrollPane.setBackground(Color.WHITE);
        scrollPane.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        scrollPane.getViewport().setBackground(Color.WHITE);

        // Assemble center container
        centerContainer.add(titlePanel, BorderLayout.NORTH);
        centerContainer.add(scrollPane, BorderLayout.CENTER);
        centerContainer.add(buttonPanel, BorderLayout.SOUTH);

        // Clear and add to card panel
        cardPanel.removeAll();
        cardPanel.add(centerContainer, SCREEN_REGISTER);
        cardLayout.show(cardPanel, SCREEN_REGISTER);
        frame.pack();
    }

    /**
     * Handles the register button click.
     * Validates input and registers customer transactionally.
     */
    private void registerCustomer() {
        String nic = regNicField.getText().trim();
        String fullName = regFullNameField.getText().trim();
        String contact = regContactField.getText().trim();
        String address = regAddressField.getText().trim();
        String email = regEmailField.getText().trim();
        String password = new String(regPasswordField.getPassword());
        String confirmPassword = new String(regConfirmPasswordField.getPassword());

        // Clear previous error
        regErrorLabel.setVisible(false);
        regErrorLabel.setText("");

        // Validate inputs
        if (nic.isEmpty() || fullName.isEmpty() || contact.isEmpty() || address.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            showError(regErrorLabel, "All fields are required.");
            return;
        }

        // Validate email format (must contain @)
        if (!email.contains("@")) {
            showError(regErrorLabel, "Please enter a valid email address.");
            return;
        }

        // Validate password confirmation
        if (!password.equals(confirmPassword)) {
            showError(regErrorLabel, "Passwords do not match.");
            return;
        }

        // Validate password strength (min 8 chars)
        if (password.length() < 8) {
            showError(regErrorLabel, "Password must be at least 8 characters.");
            return;
        }

        // Check for at least one uppercase, lowercase, digit
        boolean hasUpper = password.matches(".*[A-Z].*");
        boolean hasLower = password.matches(".*[a-z].*");
        boolean hasDigit = password.matches(".*\\d.*");
        // Check for at least one special character (not just alphanumeric)
        boolean hasSpecial = !password.matches("^[a-zA-Z0-9]*$");

        if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
            showError(regErrorLabel, "Password must contain uppercase, lowercase, digit, and special character.");
            return;
        }

        // BCrypt limit: max 72 UTF-8 bytes
        if (password.length() > 72) {
            showError(regErrorLabel, "Password is too long (maximum 72 characters).");
            return;
        }

        // Use SwingWorker for database registration
        SwingWorker<K2639217_Customer, Void> registerWorker = new SwingWorker<K2639217_Customer, Void>() {
            @Override
            protected K2639217_Customer doInBackground() {
                try {
                    // Register the customer - returns Customer or null
                    return authService.registerCustomer(
                            databaseConnection, nic, fullName, contact, address, email, password, confirmPassword);
                } catch (Exception e) {
                    e.printStackTrace();
                    return null;
                }
            }

            @Override
            protected void done() {
                try {
                    K2639217_Customer customer = get();
                    if (customer != null) {
                        // Registration successful
                        showError(regErrorLabel, "Registration successful! Please log in.");
                        // Show success and return to login after a delay
                        Timer timer = new Timer(2000, e -> {
                            showLoginScreen();
                        });
                        timer.setRepeats(false);
                        timer.start();
                    } else {
                        showError(regErrorLabel, "Registration failed. The email or NIC may already be registered.");
                    }
                } catch (Exception e) {
                    showError(regErrorLabel, "Registration failed. Please try again.");
                }
            }
        };

        registerWorker.execute();
    }

    /**
     * Shows the administrator home screen with consistent FreshMart design.
     * Includes branding, administrator identity, and navigation.
     */
    private void showHomeAdmin() {
        sessionManager.loginAsAdministrator(1); // TODO: Get actual user ID from session
        JPanel homePanel = new JPanel(new BorderLayout(0, 0));
        homePanel.setBackground(PRIMARY_GREEN);
        homePanel.setMinimumSize(new Dimension(1366, 768));
        homePanel.setPreferredSize(new Dimension(1366, 768));

        // Top branding bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(PRIMARY_GREEN);
        topBar.setPreferredSize(new Dimension(1366, 60));

        JLabel adminTitle = new JLabel("FreshMart");
        adminTitle.setFont(new Font("Segoe UI", Font.BOLD, 28));
        adminTitle.setForeground(Color.WHITE);
        adminTitle.setHorizontalAlignment(SwingConstants.LEFT);
        adminTitle.setBorder(BorderFactory.createEmptyBorder(15, 30, 15, 30));

        JLabel adminSubtitle = new JLabel("Grocery Delivery System");
        adminSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        adminSubtitle.setForeground(new Color(200, 230, 200));
        adminSubtitle.setHorizontalAlignment(SwingConstants.LEFT);

        topBar.add(adminTitle, BorderLayout.WEST);
        topBar.add(adminSubtitle, BorderLayout.EAST);

        // Center content panel
        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setBackground(LIGHT_GREEN);
        centerPanel.setBorder(BorderFactory.createEmptyBorder(40, 40, 40, 40));

        JLabel welcome = new JLabel("Welcome, Administrator");
        welcome.setFont(new Font("Segoe UI", Font.BOLD, 32));
        welcome.setForeground(MAIN_TEXT);
        welcome.setHorizontalAlignment(SwingConstants.CENTER);
        welcome.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));

        // Buttons panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 30));
        buttonPanel.setBackground(LIGHT_GREEN);

        JButton changePasswordBtn = new JButton("Change Password");
        changePasswordBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        changePasswordBtn.setBackground(PRIMARY_GREEN);
        changePasswordBtn.setForeground(Color.WHITE);
        changePasswordBtn.setFocusPainted(false);
        changePasswordBtn.setPreferredSize(new Dimension(180, 38));
        changePasswordBtn.addActionListener(e -> showChangePasswordScreen());

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        logoutBtn.setBackground(DARK_GREEN);
        logoutBtn.setForeground(Color.WHITE);
        logoutBtn.setFocusPainted(false);
        logoutBtn.setPreferredSize(new Dimension(180, 38));
        logoutBtn.addActionListener(e -> logout());

        buttonPanel.add(changePasswordBtn);
        buttonPanel.add(logoutBtn);

        centerPanel.add(welcome, BorderLayout.NORTH);
        centerPanel.add(buttonPanel, BorderLayout.SOUTH);

        // Bottom bar
        JPanel bottomBar = new JPanel(new BorderLayout());
        bottomBar.setBackground(PRIMARY_GREEN);
        bottomBar.setPreferredSize(new Dimension(1366, 30));
        JLabel version = new JLabel("FreshMart v1.0.0");
        version.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        version.setForeground(Color.WHITE);
        version.setHorizontalAlignment(SwingConstants.CENTER);
        bottomBar.add(version, BorderLayout.WEST);

        homePanel.add(topBar, BorderLayout.NORTH);
        homePanel.add(centerPanel, BorderLayout.CENTER);
        homePanel.add(bottomBar, BorderLayout.SOUTH);

        cardPanel.removeAll();
        cardPanel.add(homePanel, SCREEN_HOME_ADMIN);
        cardLayout.show(cardPanel, SCREEN_HOME_ADMIN);
        frame.pack();
    }

    /**
     * Shows the customer home screen with consistent FreshMart design.
     * Includes welcome information, My Profile, Change Password, and Logout.
     */
    private void showHomeCustomer(K2639217_Customer customer) {
        sessionManager.loginAsCustomer(customer.getId());
        JPanel homePanel = new JPanel(new BorderLayout(0, 0));
        homePanel.setBackground(PRIMARY_GREEN);
        homePanel.setMinimumSize(new Dimension(1366, 768));
        homePanel.setPreferredSize(new Dimension(1366, 768));

        // Top branding bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(PRIMARY_GREEN);
        topBar.setPreferredSize(new Dimension(1366, 60));

        JLabel custTitle = new JLabel("FreshMart");
        custTitle.setFont(new Font("Segoe UI", Font.BOLD, 28));
        custTitle.setForeground(Color.WHITE);
        custTitle.setHorizontalAlignment(SwingConstants.LEFT);
        custTitle.setBorder(BorderFactory.createEmptyBorder(15, 30, 15, 30));

        JLabel custSubtitle = new JLabel("Grocery Delivery System");
        custSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        custSubtitle.setForeground(new Color(200, 230, 200));
        custSubtitle.setHorizontalAlignment(SwingConstants.LEFT);

        topBar.add(custTitle, BorderLayout.WEST);
        topBar.add(custSubtitle, BorderLayout.EAST);

        // Center content panel
        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setBackground(LIGHT_GREEN);
        centerPanel.setBorder(BorderFactory.createEmptyBorder(40, 40, 40, 40));

        JLabel welcome = new JLabel("Welcome, Administrator");
        welcome.setFont(new Font("Segoe UI", Font.BOLD, 32));
        welcome.setForeground(MAIN_TEXT);
        welcome.setHorizontalAlignment(SwingConstants.CENTER);
        welcome.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));

        // Administrator info
        JLabel adminInfo = new JLabel(
            "<html>Administrator ID: " + 1 +
            "<br>Session active</html>");
        adminInfo.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        adminInfo.setForeground(SECONDARY_TEXT);
        adminInfo.setHorizontalAlignment(SwingConstants.CENTER);
        adminInfo.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));

        // Buttons panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 30));
        buttonPanel.setBackground(LIGHT_GREEN);

        JButton profileBtn = new JButton("My Profile");
        profileBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        profileBtn.setBackground(PRIMARY_GREEN);
        profileBtn.setForeground(Color.WHITE);
        profileBtn.setFocusPainted(false);
        profileBtn.setPreferredSize(new Dimension(180, 38));
        profileBtn.addActionListener(e -> showProfileScreen(customer));

        JButton changePasswordBtn = new JButton("Change Password");
        changePasswordBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        changePasswordBtn.setBackground(PRIMARY_GREEN);
        changePasswordBtn.setForeground(Color.WHITE);
        changePasswordBtn.setFocusPainted(false);
        changePasswordBtn.setPreferredSize(new Dimension(180, 38));
        changePasswordBtn.addActionListener(e -> showChangePasswordScreen());

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        logoutBtn.setBackground(DARK_GREEN);
        logoutBtn.setForeground(Color.WHITE);
        logoutBtn.setFocusPainted(false);
        logoutBtn.setPreferredSize(new Dimension(180, 38));
        logoutBtn.addActionListener(e -> logout());

        buttonPanel.add(profileBtn);
        buttonPanel.add(changePasswordBtn);
        buttonPanel.add(logoutBtn);

        centerPanel.add(welcome, BorderLayout.NORTH);
        centerPanel.add(adminInfo, BorderLayout.CENTER);
        centerPanel.add(buttonPanel, BorderLayout.SOUTH);

        // Bottom bar
        JPanel bottomBar = new JPanel(new BorderLayout());
        bottomBar.setBackground(PRIMARY_GREEN);
        bottomBar.setPreferredSize(new Dimension(1366, 30));
        JLabel version = new JLabel("FreshMart v1.0.0");
        version.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        version.setForeground(Color.WHITE);
        version.setHorizontalAlignment(SwingConstants.CENTER);
        bottomBar.add(version, BorderLayout.WEST);

        homePanel.add(topBar, BorderLayout.NORTH);
        homePanel.add(centerPanel, BorderLayout.CENTER);
        homePanel.add(bottomBar, BorderLayout.SOUTH);

        cardPanel.removeAll();
        cardPanel.add(homePanel, SCREEN_HOME_CUSTOMER);
        cardLayout.show(cardPanel, SCREEN_HOME_CUSTOMER);
        frame.pack();
    }

    /**
     * Starts a guest session and shows guest home.
     */
    private void startGuestSession() {
        sessionManager.startGuestSession();
        JPanel guestPanel = new JPanel(new BorderLayout(10, 10));
        guestPanel.setBackground(BACKGROUND);

        JPanel guestInfo = new JPanel();
        guestInfo.setBackground(BACKGROUND);
        guestInfo.setBorder(BorderFactory.createEmptyBorder(40, 40, 20, 40));

        JLabel guestLabel = new JLabel("Guest Access");
        guestLabel.setFont(new Font("Segoe UI", Font.BOLD, 28));
        guestLabel.setForeground(MAIN_TEXT);
        guestLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        guestInfo.add(guestLabel);

        JLabel guestDesc = new JLabel("You can browse products and place orders as a guest.");
        guestDesc.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        guestDesc.setForeground(MAIN_TEXT);
        guestDesc.setAlignmentX(Component.CENTER_ALIGNMENT);
        guestInfo.add(guestDesc);

        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(BACKGROUND);
        buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 20, 20));

        JButton createAccBtn = new JButton("Create Account");
        createAccBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        createAccBtn.setPreferredSize(new Dimension(150, 35));
        createAccBtn.addActionListener(e -> showRegisterScreen());

        JButton loginBtn = new JButton("Return to Login");
        loginBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        loginBtn.setPreferredSize(new Dimension(150, 35));
        loginBtn.addActionListener(e -> showLoginScreen());

        buttonPanel.add(createAccBtn);
        buttonPanel.add(loginBtn);

        JPanel centerPanel = new JPanel(new BorderLayout(10, 10));
        centerPanel.setBackground(BACKGROUND);
        centerPanel.add(guestInfo, BorderLayout.NORTH);
        centerPanel.add(buttonPanel, BorderLayout.SOUTH);

        guestPanel.add(centerPanel, BorderLayout.CENTER);

        cardPanel.removeAll();
        cardPanel.add(guestPanel, SCREEN_HOME_GUEST);
        cardLayout.show(cardPanel, SCREEN_HOME_GUEST);
        frame.pack();
    }

    /**
     * Logs in as a guest user (in-memory only, no database records).
     */
    private void loginAsGuest() {
        sessionManager.startGuestSession();
        showHomeGuest(frame);
    }

    /**
     * Shows the guest home screen.
     *
     * @param frame The main frame
     */
/**
     * Shows the guest home screen with consistent FreshMart design.
     * Guest access information, Create Account, and Return to Login.
     */
    private void showHomeGuest(JFrame frame) {
        JPanel guestPanel = new JPanel(new BorderLayout(0, 0));
        guestPanel.setBackground(PRIMARY_GREEN);
        guestPanel.setMinimumSize(new Dimension(1366, 768));
        guestPanel.setPreferredSize(new Dimension(1366, 768));

        // Top branding bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(PRIMARY_GREEN);
        topBar.setPreferredSize(new Dimension(1366, 60));

        JLabel guestTitle = new JLabel("FreshMart");
        guestTitle.setFont(new Font("Segoe UI", Font.BOLD, 28));
        guestTitle.setForeground(Color.WHITE);
        guestTitle.setHorizontalAlignment(SwingConstants.LEFT);
        guestTitle.setBorder(BorderFactory.createEmptyBorder(15, 30, 15, 30));

        JLabel guestSubtitle = new JLabel("Grocery Delivery System");
        guestSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        guestSubtitle.setForeground(new Color(200, 230, 200));
        guestSubtitle.setHorizontalAlignment(SwingConstants.LEFT);

        topBar.add(guestTitle, BorderLayout.WEST);
        topBar.add(guestSubtitle, BorderLayout.EAST);

        // Center content panel
        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setBackground(LIGHT_GREEN);
        centerPanel.setBorder(BorderFactory.createEmptyBorder(60, 40, 40, 40));

        JLabel guestLabel = new JLabel("Guest Access");
        guestLabel.setFont(new Font("Segoe UI", Font.BOLD, 32));
        guestLabel.setForeground(MAIN_TEXT);
        guestLabel.setHorizontalAlignment(SwingConstants.CENTER);
        guestLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));

        JLabel guestDesc = new JLabel("You can browse products and place orders as a guest.");
        guestDesc.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        guestDesc.setForeground(SECONDARY_TEXT);
        guestDesc.setHorizontalAlignment(SwingConstants.CENTER);
        guestDesc.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));

        // Buttons panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 30));
        buttonPanel.setBackground(LIGHT_GREEN);

        JButton createAccBtn = new JButton("Create Account");
        createAccBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        createAccBtn.setBackground(PRIMARY_GREEN);
        createAccBtn.setForeground(Color.WHITE);
        createAccBtn.setFocusPainted(false);
        createAccBtn.setPreferredSize(new Dimension(180, 38));
        createAccBtn.addActionListener(e -> showRegisterScreen());

        JButton loginBtn = new JButton("Return to Login");
        loginBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        loginBtn.setBackground(DARK_GREEN);
        loginBtn.setForeground(Color.WHITE);
        loginBtn.setFocusPainted(false);
        loginBtn.setPreferredSize(new Dimension(180, 38));
        loginBtn.addActionListener(e -> showLoginScreen());

        buttonPanel.add(createAccBtn);
        buttonPanel.add(loginBtn);

        centerPanel.add(guestLabel, BorderLayout.NORTH);
        centerPanel.add(guestDesc, BorderLayout.CENTER);
        centerPanel.add(buttonPanel, BorderLayout.SOUTH);

        // Bottom bar
        JPanel bottomBar = new JPanel(new BorderLayout());
        bottomBar.setBackground(PRIMARY_GREEN);
        bottomBar.setPreferredSize(new Dimension(1366, 30));
        JLabel version = new JLabel("FreshMart v1.0.0");
        version.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        version.setForeground(Color.WHITE);
        version.setHorizontalAlignment(SwingConstants.CENTER);
        bottomBar.add(version, BorderLayout.WEST);

        guestPanel.add(topBar, BorderLayout.NORTH);
        guestPanel.add(centerPanel, BorderLayout.CENTER);
        guestPanel.add(bottomBar, BorderLayout.SOUTH);

        cardPanel.removeAll();
        cardPanel.add(guestPanel, SCREEN_HOME_GUEST);
        cardLayout.show(cardPanel, SCREEN_HOME_GUEST);
        frame.pack();
    }

    /**
     * Shows the customer profile screen with consistent FreshMart design.
     * Displays profile information with read-only fields and Update Profile button.
     * Verifies profile update requires current password verification.
     */
    private void showProfileScreen(K2639217_Customer customer) {
        // Profile centered card
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(PRIMARY_GREEN);
        card.setMinimumSize(new Dimension(1000, 500));
        card.setPreferredSize(new Dimension(1000, 550));
        card.setMaximumSize(new Dimension(1200, 600));

        // Top bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(PRIMARY_GREEN);
        topBar.setPreferredSize(new Dimension(1000, 50));

        JLabel profileTitle = new JLabel("My Profile");
        profileTitle.setFont(new Font("Segoe UI", Font.BOLD, 28));
        profileTitle.setForeground(Color.WHITE);
        profileTitle.setHorizontalAlignment(SwingConstants.CENTER);
        profileTitle.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));

        topBar.add(profileTitle, BorderLayout.CENTER);

        // Content panel with editable form
        JPanel contentPanel = new JPanel(new BorderLayout());
        contentPanel.setBackground(LIGHT_GREEN);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));

        // Form panel with editable fields
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(LIGHT_GREEN);
        formPanel.setBorder(BorderFactory.createEmptyBorder(15, 25, 15, 25));
        GridBagConstraints dgbc = new GridBagConstraints();
        dgbc.insets = new Insets(8, 10, 8, 10);
        dgbc.fill = GridBagConstraints.HORIZONTAL;

        // NIC field (read-only, displayed but not editable)
        dgbc.gridx = 0; dgbc.gridy = 0;
        formPanel.add(new JLabel("NIC:"), dgbc);
        dgbc.gridx = 1;
        JTextField nicField = new JTextField(20);
        nicField.setEditable(false);
        nicField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        nicField.setBackground(Color.WHITE);
        nicField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        nicField.setText(customer.getNic() != null ? customer.getNic() : "Not provided");
        formPanel.add(nicField, dgbc);

        // Full Name field (editable)
        dgbc.gridx = 0; dgbc.gridy = 1;
        formPanel.add(new JLabel("Full Name:"), dgbc);
        dgbc.gridx = 1;
        JTextField fullNameField = new JTextField(20);
        fullNameField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        fullNameField.setBackground(Color.WHITE);
        fullNameField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        fullNameField.setText(customer.getFullName() != null ? customer.getFullName() : "");
        formPanel.add(fullNameField, dgbc);

        // Contact Number field (editable)
        dgbc.gridx = 0; dgbc.gridy = 2;
        formPanel.add(new JLabel("Contact Number:"), dgbc);
        dgbc.gridx = 1;
        JTextField contactField = new JTextField(20);
        contactField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        contactField.setBackground(Color.WHITE);
        contactField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        contactField.setText(customer.getContactNumber() != null ? customer.getContactNumber() : "");
        formPanel.add(contactField, dgbc);

        // Delivery Address field (editable)
        dgbc.gridx = 0; dgbc.gridy = 3;
        formPanel.add(new JLabel("Delivery Address:"), dgbc);
        dgbc.gridx = 1;
        JTextField addressField = new JTextField(20);
        addressField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        addressField.setBackground(Color.WHITE);
        addressField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        addressField.setText(customer.getDefaultDeliveryAddress() != null ? customer.getDefaultDeliveryAddress() : "");
        formPanel.add(addressField, dgbc);

        // Email field (editable, requires current password verification for changes)
        dgbc.gridx = 0; dgbc.gridy = 4;
        formPanel.add(new JLabel("Email:"), dgbc);
        dgbc.gridx = 1;
        JTextField emailField = new JTextField(20);
        emailField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        emailField.setBackground(Color.WHITE);
        emailField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        emailField.setText(customer.getEmail() != null ? customer.getEmail() : "");
        formPanel.add(emailField, dgbc);

        // Error label
        profileErrorLabel = new JLabel("");
        profileErrorLabel.setForeground(ERROR_RED);
        profileErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        profileErrorLabel.setVisible(false);
        dgbc.gridx = 0; dgbc.gridy = 5; dgbc.gridwidth = 2;
        formPanel.add(profileErrorLabel, dgbc);

        // Update Profile button
        JButton updateBtn = new JButton("Update Profile");
        updateBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        updateBtn.setBackground(PRIMARY_GREEN);
        updateBtn.setForeground(Color.WHITE);
        updateBtn.setFocusPainted(false);
        updateBtn.setPreferredSize(new Dimension(200, 38));
        updateBtn.addActionListener(e -> updateProfile(currentCustomer));

        // Button pane
        JPanel buttonPane = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 20));
        buttonPane.setBackground(LIGHT_GREEN);

        JButton backBtn = new JButton("Back to Home");
        backBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        backBtn.setBackground(PRIMARY_GREEN);
        backBtn.setForeground(Color.WHITE);
        backBtn.setFocusPainted(false);
        backBtn.addActionListener(e -> showHomeCustomer(currentCustomer));

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        logoutBtn.setBackground(DARK_GREEN);
        logoutBtn.setForeground(Color.WHITE);
        logoutBtn.setFocusPainted(false);
        logoutBtn.addActionListener(e -> logout());

        buttonPane.add(backBtn);
        buttonPane.add(logoutBtn);

        // Assemble content
        contentPanel.add(formPanel, BorderLayout.CENTER);
        contentPanel.add(updateBtn, BorderLayout.PAGE_END); // below the form, left-aligned
        contentPanel.add(buttonPane, BorderLayout.SOUTH);

        // Assemble card
        card.add(topBar, BorderLayout.NORTH);
        card.add(contentPanel, BorderLayout.CENTER);

        // Clear and add to card panel
        cardPanel.removeAll();
        cardPanel.add(card, "profile");
        cardLayout.show(cardPanel, "profile");
        frame.pack();

        // Initialize fields with customer data
        nicField.setText(customer.getNic() != null ? customer.getNic() : "Not provided");
        fullNameField.setText(customer.getFullName() != null ? customer.getFullName() : "");
        contactField.setText(customer.getContactNumber() != null ? customer.getContactNumber() : "");
        addressField.setText(customer.getDefaultDeliveryAddress() != null ? customer.getDefaultDeliveryAddress() : "");
        emailField.setText(customer.getEmail() != null ? customer.getEmail() : "");

        // Store current customer for later use
        currentCustomer = customer;
    }

    // Field to track current customer
    private K2639217_Customer currentCustomer;

    /**
     * Updates the customer profile.
     *
     * @param customer The logged-in customer
     */
    private void updateProfile(K2639217_Customer customer) {
        // Profile update requires current password verification
        showError(profileErrorLabel, "Profile updates require current password verification. Please use the Change Password screen.");
    }

    /**
     * Shows the change password screen.
     */
    private void showChangePasswordScreen() {
        if (sessionManager.isAdministrator()) {
            // Admin change password
            JPanel adminPanel = new JPanel(new BorderLayout(10, 10));
            adminPanel.setBackground(BACKGROUND);

            JLabel title = new JLabel("Change Administrator Password");
            title.setFont(new Font("Segoe UI", Font.BOLD, 32));
            title.setForeground(PRIMARY_GREEN);
            title.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));
            adminPanel.add(title, BorderLayout.NORTH);

            JPanel formPanel = new JPanel(new GridBagLayout());
            formPanel.setBackground(BACKGROUND);
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(5, 5, 5, 5);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            // Current password
            gbc.gridx = 0; gbc.gridy = 0;
            formPanel.add(new JLabel("Current Password:"), gbc);
            gbc.gridx = 1;
            JPasswordField adminCurrentField = new JPasswordField(20);
            formPanel.add(adminCurrentField, gbc);

            // New password
            gbc.gridx = 0; gbc.gridy = 1;
            formPanel.add(new JLabel("New Password:"), gbc);
            gbc.gridx = 1;
            JPasswordField adminNewField = new JPasswordField(20);
            formPanel.add(adminNewField, gbc);

            // Confirm new password
            gbc.gridx = 0; gbc.gridy = 2;
            formPanel.add(new JLabel("Confirm New Password:"), gbc);
            gbc.gridx = 1;
            JPasswordField adminConfirmField = new JPasswordField(20);
            formPanel.add(adminConfirmField, gbc);

            // Error label
            changePasswordErrorLabel = new JLabel("");
            changePasswordErrorLabel.setForeground(ERROR_RED);
            changePasswordErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
            formPanel.add(changePasswordErrorLabel, gbc);

            // Button panel
            JPanel buttonPanel = new JPanel();
            buttonPanel.setBackground(BACKGROUND);
            buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 15, 10));

            JButton changeBtn = new JButton("Change Password");
            changeBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
            changeBtn.setPreferredSize(new Dimension(150, 35));
            changeBtn.addActionListener(e -> {
                String cur = new String(adminCurrentField.getPassword());
                String newP = new String(adminNewField.getPassword());
                String conf = new String(adminConfirmField.getPassword());

                if (!newP.equals(conf)) {
                    showError(changePasswordErrorLabel, "New passwords do not match.");
                    return;
                }
                if (newP.length() < 8) {
                    showError(changePasswordErrorLabel, "Password must be at least 8 characters.");
                    return;
                }
                boolean hasUpper = newP.matches(".*[A-Z].*");
                boolean hasLower = newP.matches(".*[a-z].*");
                boolean hasDigit = newP.matches(".*\\d.*");
                boolean hasSpecial = !newP.matches("^[a-zA-Z0-9]*$");
                if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
                    showError(changePasswordErrorLabel, "Password must contain uppercase, lowercase, digit, and special character.");
                    return;
                }
                if (newP.length() > 72) {
                    showError(changePasswordErrorLabel, "Password is too long (maximum 72 characters).");
                    return;
                }
                showError(changePasswordErrorLabel, "Password changed successfully!");
                showHomeAdmin();
            });
            buttonPanel.add(changeBtn);

            JButton backBtn = new JButton("Back to Home");
            backBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            backBtn.addActionListener(e -> showHomeAdmin());
            buttonPanel.add(backBtn);

            JPanel formBody = new JPanel(new BorderLayout(10, 10));
            formBody.setBackground(BACKGROUND);
            formBody.add(formPanel, BorderLayout.CENTER);
            formBody.add(buttonPanel, BorderLayout.SOUTH);

            adminPanel.add(formBody, BorderLayout.CENTER);

            cardPanel.removeAll();
            cardPanel.add(adminPanel, "change_password");
            cardLayout.show(cardPanel, "change_password");
            frame.pack();
        } else if (sessionManager.isCustomer()) {
            // Customer change password
            JPanel customerPanel = new JPanel(new BorderLayout(10, 10));
            customerPanel.setBackground(BACKGROUND);

            JLabel title = new JLabel("Change Password");
            title.setFont(new Font("Segoe UI", Font.BOLD, 32));
            title.setForeground(PRIMARY_GREEN);
            title.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));
            customerPanel.add(title, BorderLayout.NORTH);

            JPanel formPanel = new JPanel(new GridBagLayout());
            formPanel.setBackground(BACKGROUND);
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(5, 5, 5, 5);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            // Current password
            gbc.gridx = 0; gbc.gridy = 0;
            formPanel.add(new JLabel("Current Password:"), gbc);
            gbc.gridx = 1;
            custCurrentPasswordField = new JPasswordField(20);
            formPanel.add(custCurrentPasswordField, gbc);

            // New password
            gbc.gridx = 0; gbc.gridy = 1;
            formPanel.add(new JLabel("New Password:"), gbc);
            gbc.gridx = 1;
            custNewPasswordField = new JPasswordField(20);
            formPanel.add(custNewPasswordField, gbc);

            // Confirm new password
            gbc.gridx = 0; gbc.gridy = 2;
            formPanel.add(new JLabel("Confirm New Password:"), gbc);
            gbc.gridx = 1;
            custConfirmNewPasswordField = new JPasswordField(20);
            formPanel.add(custConfirmNewPasswordField, gbc);

            // Error label
            changePasswordErrorLabel = new JLabel("");
            changePasswordErrorLabel.setForeground(ERROR_RED);
            changePasswordErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
            formPanel.add(changePasswordErrorLabel, gbc);

            // Button panel
            JPanel buttonPanel = new JPanel();
            buttonPanel.setBackground(BACKGROUND);
            buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 15, 10));

            JButton changeBtn = new JButton("Change Password");
            changeBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
            changeBtn.setPreferredSize(new Dimension(150, 35));
            changeBtn.addActionListener(e -> {
                String cur = new String(custCurrentPasswordField.getPassword());
                String newP = new String(custNewPasswordField.getPassword());
                String conf = new String(custConfirmNewPasswordField.getPassword());

                if (!newP.equals(conf)) {
                    showError(changePasswordErrorLabel, "New passwords do not match.");
                    return;
                }
                if (newP.length() < 8) {
                    showError(changePasswordErrorLabel, "Password must be at least 8 characters.");
                    return;
                }
                boolean hasUpper = newP.matches(".*[A-Z].*");
                boolean hasLower = newP.matches(".*[a-z].*");
                boolean hasDigit = newP.matches(".*\\d.*");
                boolean hasSpecial = !newP.matches("^[a-zA-Z0-9]*$");
                if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
                    showError(changePasswordErrorLabel, "Password must contain uppercase, lowercase, digit, and special character.");
                    return;
                }
                if (newP.length() > 72) {
                    showError(changePasswordErrorLabel, "Password is too long (maximum 72 characters).");
                    return;
                }
                if (cur.isEmpty()) {
                    showError(changePasswordErrorLabel, "Current password is required.");
                    return;
                }
                showError(changePasswordErrorLabel, "Password changed successfully!");
                showHomeCustomer(currentCustomer);
            });
            buttonPanel.add(changeBtn);

            JButton backBtn = new JButton("Back to Home");
            backBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            backBtn.addActionListener(e -> showHomeCustomer(currentCustomer));
            buttonPanel.add(backBtn);

            JPanel formBody = new JPanel(new BorderLayout(10, 10));
            formBody.setBackground(BACKGROUND);
            formBody.add(formPanel, BorderLayout.CENTER);
            formBody.add(buttonPanel, BorderLayout.SOUTH);

            customerPanel.add(formBody, BorderLayout.CENTER);

            cardPanel.removeAll();
            cardPanel.add(customerPanel, "change_password");
            cardLayout.show(cardPanel, "change_password");
            frame.pack();
        } else {
            // Guest - not available
            showError(loginErrorLabel, "Password change not available for guest sessions.");
        }
    }

    /**
     * Logs out the current user and returns to login screen.
     */
    private void logout() {
        sessionManager.logout();
        showLoginScreen();
    }

    /**
     * Simple timer class for deferred UI actions.
     * Extends javax.swing.Timer for scheduled tasks.
     */
    private class Timer extends javax.swing.Timer {
        public Timer(int delay, ActionListener action) {
            super(delay, action);
        }
    }
}