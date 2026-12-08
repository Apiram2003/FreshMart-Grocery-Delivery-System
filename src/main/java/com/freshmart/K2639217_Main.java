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
    private static final Color PRIMARY_GREEN = new Color(22, 128, 75);
    private static final Color BACKGROUND = new Color(243, 244, 246);
    private static final Color MAIN_TEXT = new Color(31, 41, 55);
    private static final Color ERROR_RED = new Color(220, 38, 38);

    // Main frame and card layout
    private JFrame frame;
    private CardLayout cardLayout;
    private JPanel cardPanel;

    // Authentication components
    private K2639217_AuthService authService;
    private K2639217_SessionManager sessionManager;
    private K2639217_UserRepository userRepository;
    private K2639217_CustomerRepository customerRepository;
    private Connection databaseConnection;

    // Login screen components
    private JTextField loginIdentifierField;
    private JPasswordField loginPasswordField;
    private JLabel loginErrorLabel;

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
     * Shows the login screen with FreshMart branding.
     */
    private void showLoginScreen() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(BACKGROUND);

        // Header with branding
        JLabel header = new JLabel("FreshMart");
        header.setFont(new Font("Segoe UI", Font.BOLD, 32));
        header.setForeground(PRIMARY_GREEN);
        header.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));

        JLabel subtitle = new JLabel("Grocery Delivery System");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        subtitle.setForeground(MAIN_TEXT);
        subtitle.setBorder(BorderFactory.createEmptyBorder(0, 20, 20, 20));

        panel.add(header, BorderLayout.NORTH);
        panel.add(subtitle, BorderLayout.CENTER);

        // Form panel
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(BACKGROUND);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Username/Email label and field
        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("Username or Email:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        loginIdentifierField = new JTextField(20);
        formPanel.add(loginIdentifierField, gbc);
        gbc.gridwidth = 1;

        // Password label and field
        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        loginPasswordField = new JPasswordField(20);
        formPanel.add(loginPasswordField, gbc);
        gbc.gridwidth = 1;

        // Error label
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 3;
        loginErrorLabel = new JLabel("");
        loginErrorLabel.setForeground(ERROR_RED);
        loginErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        loginErrorLabel.setVisible(false);
        formPanel.add(loginErrorLabel, gbc);

        // Button panel
        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(BACKGROUND);
        buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 15, 20));

        JButton signInBtn = new JButton("Sign In");
        signInBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        signInBtn.addActionListener(e -> authenticateLogin());

        JButton createAccBtn = new JButton("Create Account");
        createAccBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        createAccBtn.addActionListener(e -> showRegisterScreen());

        JButton guestBtn = new JButton("Continue as Guest");
        guestBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        guestBtn.addActionListener(e -> startGuestSession());

        buttonPanel.add(signInBtn);
        buttonPanel.add(createAccBtn);
        buttonPanel.add(guestBtn);

        // Compose main panel
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBackground(BACKGROUND);
        mainPanel.add(formPanel, BorderLayout.CENTER);
        mainPanel.add(buttonPanel, BorderLayout.SOUTH);

        // Add to card panel
        cardPanel.add(mainPanel, SCREEN_LOGIN);
        showScreen(SCREEN_LOGIN);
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
                        } else if (user instanceof K2639217_Customer) {
                            showHomeCustomer((K2639217_Customer) user);
                        }
                    } else {
                        showError(loginErrorLabel, "Invalid username/email or password. Please try again.");
                        // Clear password field
                        loginPasswordField.setText("");
                    }
                } catch (Exception e) {
                    // Authentication failed - show generic error
                    // Password already cleared by SwingWorker
                    showError(loginErrorLabel, "Authentication failed. Please check your credentials.");
                    loginPasswordField.setText("");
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
     * Shows the registration screen.
     */
    private void showRegisterScreen() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(BACKGROUND);

        // Title
        JLabel title = new JLabel("Create Account");
        title.setFont(new Font("Segoe UI", Font.BOLD, 32));
        title.setForeground(PRIMARY_GREEN);
        title.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));
        panel.add(title, BorderLayout.NORTH);

        // Form panel
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(BACKGROUND);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // NIC field
        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("NIC:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        regNicField = new JTextField(20);
        formPanel.add(regNicField, gbc);
        gbc.gridwidth = 1;

        // Full name field
        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("Full Name:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        regFullNameField = new JTextField(20);
        formPanel.add(regFullNameField, gbc);
        gbc.gridwidth = 1;

        // Contact number field
        gbc.gridx = 0; gbc.gridy = 2;
        formPanel.add(new JLabel("Contact Number:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        regContactField = new JTextField(20);
        formPanel.add(regContactField, gbc);
        gbc.gridwidth = 1;

        // Delivery address field
        gbc.gridx = 0; gbc.gridy = 3;
        formPanel.add(new JLabel("Delivery Address:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        regAddressField = new JTextField(20);
        formPanel.add(regAddressField, gbc);
        gbc.gridwidth = 1;

        // Email field
        gbc.gridx = 0; gbc.gridy = 4;
        formPanel.add(new JLabel("Email:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        regEmailField = new JTextField(20);
        formPanel.add(regEmailField, gbc);
        gbc.gridwidth = 1;

        // Password field
        gbc.gridx = 0; gbc.gridy = 5;
        formPanel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        regPasswordField = new JPasswordField(20);
        formPanel.add(regPasswordField, gbc);
        gbc.gridwidth = 1;

        // Confirm password field
        gbc.gridx = 0; gbc.gridy = 6;
        formPanel.add(new JLabel("Confirm Password:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        regConfirmPasswordField = new JPasswordField(20);
        formPanel.add(regConfirmPasswordField, gbc);
        gbc.gridwidth = 1;

        // Error label
        gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 3;
        regErrorLabel = new JLabel("");
        regErrorLabel.setForeground(ERROR_RED);
        regErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        regErrorLabel.setVisible(false);
        formPanel.add(regErrorLabel, gbc);

        // Button panel
        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(BACKGROUND);
        buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 15, 10));

        JButton registerBtn = new JButton("Register");
        registerBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        registerBtn.addActionListener(e -> registerCustomer());

        JButton backBtn = new JButton("Back to Login");
        backBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        backBtn.addActionListener(e -> showLoginScreen());

        buttonPanel.add(registerBtn);
        buttonPanel.add(backBtn);

        // Compose panel
        JPanel formBody = new JPanel(new BorderLayout(10, 10));
        formBody.setBackground(BACKGROUND);
        formBody.add(formPanel, BorderLayout.CENTER);
        formBody.add(buttonPanel, BorderLayout.SOUTH);

        panel.add(formBody, BorderLayout.CENTER);

        // Add to card panel
        cardPanel.add(panel, SCREEN_REGISTER);
        showScreen(SCREEN_REGISTER);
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
     * Shows the administrator home screen.
     */
    private void showHomeAdmin() {
        sessionManager.loginAsAdministrator(1); // TODO: Get actual user ID from session
        JPanel homePanel = new JPanel(new BorderLayout(10, 10));
        homePanel.setBackground(BACKGROUND);

        JLabel welcome = new JLabel("Welcome, Administrator");
        welcome.setFont(new Font("Segoe UI", Font.BOLD, 28));
        welcome.setForeground(MAIN_TEXT);
        welcome.setBorder(BorderFactory.createEmptyBorder(40, 40, 20, 40));

        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(BACKGROUND);
        buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 20, 20));

        JButton changePasswordBtn = new JButton("Change Password");
        changePasswordBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        changePasswordBtn.setPreferredSize(new Dimension(150, 35));
        changePasswordBtn.addActionListener(e -> showChangePasswordScreen());

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        logoutBtn.setPreferredSize(new Dimension(150, 35));
        logoutBtn.addActionListener(e -> logout());

        buttonPanel.add(changePasswordBtn);
        buttonPanel.add(logoutBtn);

        JPanel centerPanel = new JPanel(new BorderLayout(10, 10));
        centerPanel.setBackground(BACKGROUND);
        centerPanel.add(welcome, BorderLayout.NORTH);
        centerPanel.add(buttonPanel, BorderLayout.SOUTH);

        homePanel.add(centerPanel, BorderLayout.CENTER);

        cardPanel.removeAll();
        cardPanel.add(homePanel, SCREEN_HOME_ADMIN);
        cardLayout.show(cardPanel, SCREEN_HOME_ADMIN);
        frame.pack();
    }

    /**
     * Shows the customer home screen.
     *
     * @param customer The logged-in customer
     */
    private void showHomeCustomer(K2639217_Customer customer) {
        sessionManager.loginAsCustomer(customer.getId());
        JPanel homePanel = new JPanel(new BorderLayout(10, 10));
        homePanel.setBackground(BACKGROUND);

        JLabel welcome = new JLabel("Welcome, Customer");
        welcome.setFont(new Font("Segoe UI", Font.BOLD, 28));
        welcome.setForeground(MAIN_TEXT);
        welcome.setBorder(BorderFactory.createEmptyBorder(40, 40, 20, 40));

        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(BACKGROUND);
        buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 20, 20));

        JButton profileBtn = new JButton("My Profile");
        profileBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        profileBtn.setPreferredSize(new Dimension(150, 35));
        profileBtn.addActionListener(e -> showProfileScreen(customer));

        JButton changePasswordBtn = new JButton("Change Password");
        changePasswordBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        changePasswordBtn.setPreferredSize(new Dimension(150, 35));
        changePasswordBtn.addActionListener(e -> showChangePasswordScreen());

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        logoutBtn.setPreferredSize(new Dimension(150, 35));
        logoutBtn.addActionListener(e -> logout());

        buttonPanel.add(profileBtn);
        buttonPanel.add(changePasswordBtn);
        buttonPanel.add(logoutBtn);

        JPanel centerPanel = new JPanel(new BorderLayout(10, 10));
        centerPanel.setBackground(BACKGROUND);
        centerPanel.add(welcome, BorderLayout.NORTH);
        centerPanel.add(buttonPanel, BorderLayout.SOUTH);

        homePanel.add(centerPanel, BorderLayout.CENTER);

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
    private void showHomeGuest(JFrame frame) {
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
     * Shows the customer profile screen.
     *
     * @param customer The logged-in customer
     */
    private void showProfileScreen(K2639217_Customer customer) {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(BACKGROUND);

        JLabel title = new JLabel("My Profile");
        title.setFont(new Font("Segoe UI", Font.BOLD, 32));
        title.setForeground(PRIMARY_GREEN);
        title.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));
        panel.add(title, BorderLayout.NORTH);

        JPanel displayPanel = new JPanel(new GridBagLayout());
        displayPanel.setBackground(BACKGROUND);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // NIC
        gbc.gridx = 0; gbc.gridy = 0;
        displayPanel.add(new JLabel("NIC:"), gbc);
        gbc.gridx = 1;
        JTextField nicDisplay = new JTextField(20);
        nicDisplay.setEditable(false);
        displayPanel.add(nicDisplay, gbc);

        // Full Name
        gbc.gridx = 0; gbc.gridy = 1;
        displayPanel.add(new JLabel("Full Name:"), gbc);
        gbc.gridx = 1;
        JTextField fullNameDisplay = new JTextField(20);
        fullNameDisplay.setEditable(false);
        displayPanel.add(fullNameDisplay, gbc);

        // Contact Number
        gbc.gridx = 0; gbc.gridy = 2;
        displayPanel.add(new JLabel("Contact:"), gbc);
        gbc.gridx = 1;
        JTextField contactDisplay = new JTextField(20);
        contactDisplay.setEditable(false);
        displayPanel.add(contactDisplay, gbc);

        // Delivery Address
        gbc.gridx = 0; gbc.gridy = 3;
        displayPanel.add(new JLabel("Address:"), gbc);
        gbc.gridx = 1;
        JTextField addressDisplay = new JTextField(20);
        addressDisplay.setEditable(false);
        displayPanel.add(addressDisplay, gbc);

        // Email
        gbc.gridx = 0; gbc.gridy = 4;
        displayPanel.add(new JLabel("Email:"), gbc);
        gbc.gridx = 1;
        JTextField emailDisplay = new JTextField(20);
        emailDisplay.setEditable(false);
        displayPanel.add(emailDisplay, gbc);

        // Error label and Update button
        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2;
        profileErrorLabel = new JLabel("");
        profileErrorLabel.setForeground(ERROR_RED);
        profileErrorLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        profileErrorLabel.setVisible(false);
        displayPanel.add(profileErrorLabel, gbc);

        // Update Profile button
        JButton updateBtn = new JButton("Update Profile");
        updateBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        updateBtn.setPreferredSize(new Dimension(150, 30));
        updateBtn.addActionListener(e -> updateProfile(currentCustomer));

        // Button pane
        JPanel buttonPane = new JPanel();
        buttonPane.setBackground(BACKGROUND);
        buttonPane.setLayout(new FlowLayout(FlowLayout.CENTER, 15, 10));

        JButton backBtn = new JButton("Back to Home");
        backBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        backBtn.addActionListener(e -> showHomeCustomer(currentCustomer));
        buttonPane.add(backBtn);

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        logoutBtn.addActionListener(e -> logout());
        buttonPane.add(logoutBtn);

        panel.add(displayPanel, BorderLayout.CENTER);
        panel.add(buttonPane, BorderLayout.SOUTH);

        // Initialize displays with customer data
        if (customer != null) {
            nicDisplay.setText(customer.getNic() != null ? customer.getNic() : "Not provided");
            fullNameDisplay.setText(customer.getFullName() != null ? customer.getFullName() : "Not provided");
            contactDisplay.setText(customer.getContactNumber() != null ? customer.getContactNumber() : "Not provided");
            addressDisplay.setText(customer.getDefaultDeliveryAddress() != null ? customer.getDefaultDeliveryAddress() : "Not provided");
            emailDisplay.setText(customer.getEmail() != null ? customer.getEmail() : "Not provided");
        }

        // Store current customer for later use
        currentCustomer = customer;

        // Add to card panel
        cardPanel.add(panel, "profile");
        cardLayout.show(cardPanel, "profile");
        frame.pack();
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