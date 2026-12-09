package com.freshmart;

import com.formdev.flatlaf.FlatLightLaf;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.gui.K2639217_InventoryPanel;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Role;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_InventoryService;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.session.K2639217_SessionManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Main application window for FreshMart Grocery Delivery System.
 * Provides authentication GUI with login, role-based home screens,
 * and CardLayout for screen navigation. Uses SwingWorker for database operations.
 */
public class K2639217_Main {
    private K2639217_UserRepository userRepository;
    private K2639217_CustomerRepository customerRepository;
    private K2639217_ProductRepository productRepository;
    private K2639217_StockMovementRepository movementRepository;
    private K2639217_InventoryService inventoryService;
    private K2639217_ProductService productService;
    private K2639217_AuthService authService;
    private JFrame mainFrame;
    private CardLayout cardLayout;
    private JPanel contentPanel;
    private K2639217_DatabaseConfig databaseConfig;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                FlatLightLaf.setup();
                new K2639217_Main().createApplication();
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    private void createApplication() {
        userRepository = new K2639217_UserRepository();
        customerRepository = new K2639217_CustomerRepository();
        productRepository = new K2639217_ProductRepository();
        movementRepository = new K2639217_StockMovementRepository();

        // Initialize database config
        databaseConfig = new K2639217_DatabaseConfig();
        databaseConfig.load();

        // Initialize AuthService with repositories
        authService = new K2639217_AuthService(userRepository, customerRepository);

        // Initialize product service
        productService = new K2639217_ProductService(productRepository);

        // Initialize inventory service
        inventoryService = new K2639217_InventoryService(productRepository, movementRepository);

        // Set up the main frame
        mainFrame = new JFrame("FreshMart Grocery Delivery System");
        mainFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        mainFrame.setMinimumSize(new Dimension(1366, 768));
        mainFrame.setExtendedState(JFrame.MAXIMIZED_BOTH);

        cardLayout = new CardLayout();
        contentPanel = new JPanel(cardLayout);
        contentPanel.setBackground(Color.WHITE);

        mainFrame.add(contentPanel);
        mainFrame.setVisible(true);

        // Show login screen first
        showLoginScreen();
    }

    private void showLoginScreen() {
        JPanel loginPanel = new JPanel(new GridBagLayout());
        loginPanel.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLabel = new JLabel("FreshMart Login");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 24));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        loginPanel.add(titleLabel, gbc);

        JLabel userLabel = new JLabel("Username:");
        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 1;
        loginPanel.add(userLabel, gbc);

        JTextField userField = new JTextField(15);
        gbc.gridx = 1; gbc.gridy = 1; gbc.gridwidth = 1;
        loginPanel.add(userField, gbc);

        JLabel passLabel = new JLabel("Password:");
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 1;
        loginPanel.add(passLabel, gbc);

        JPasswordField passField = new JPasswordField(15);
        gbc.gridx = 1; gbc.gridy = 2; gbc.gridwidth = 1;
        loginPanel.add(passField, gbc);

        JButton loginBtn = new JButton("Login");
        loginBtn.addActionListener(e -> {
            String username = userField.getText().trim();
            char[] passwordChars = passField.getPassword();
            String password = passwordChars.length > 0 ? new String(passwordChars).trim() : "";
            java.util.Arrays.fill(passwordChars, ' ');

            if (username.isEmpty() || password.isEmpty()) {
                JOptionPane.showMessageDialog(loginPanel, "Please enter both username and password.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            // Create database connection for authentication
            K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(databaseConfig);
            Connection connection = null;
            try {
                connection = dbConn.getConnection();
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(loginPanel, "Database connection error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (connection != null) {
                try {
                    // Try administrator login first
                    K2639217_Administrator admin = authService.loginAdministrator(connection, username, password);
                    if (admin != null) {
                        // Login successful as administrator
                        K2639217_SessionManager sessionManager = new K2639217_SessionManager();
                        sessionManager.loginAsAdministrator(admin.getId());
                        showHomeScreen();
                        return;
                    }
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(loginPanel, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        loginPanel.add(loginBtn, gbc);

        JButton registerBtn = new JButton("Register as Customer");
        registerBtn.addActionListener(e -> showRegistrationScreen(loginPanel));
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        loginPanel.add(registerBtn, gbc);

        contentPanel.add(loginPanel, "login");
        cardLayout.show(contentPanel, "login");
    }

    private void showRegistrationScreen(JPanel parentPanel) {
        JPanel regPanel = new JPanel(new GridBagLayout());
        regPanel.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLabel = new JLabel("FreshMart Registration");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 24));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        regPanel.add(titleLabel, gbc);

        JLabel nameLabel = new JLabel("Full Name:");
        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 1;
        regPanel.add(nameLabel, gbc);

        JTextField nameField = new JTextField(15);
        gbc.gridx = 1; gbc.gridy = 1; gbc.gridwidth = 1;
        regPanel.add(nameField, gbc);

        JLabel userLabel = new JLabel("Email/Username:");
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 1;
        regPanel.add(userLabel, gbc);

        JTextField regUserField = new JTextField(15);
        gbc.gridx = 1; gbc.gridy = 2; gbc.gridwidth = 1;
        regPanel.add(regUserField, gbc);

        JLabel passLabel = new JLabel("Password:");
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 1;
        regPanel.add(passLabel, gbc);

        JPasswordField regPassField = new JPasswordField(15);
        gbc.gridx = 1; gbc.gridy = 3; gbc.gridwidth = 1;
        regPanel.add(regPassField, gbc);

        JLabel nicLabel = new JLabel("NIC:");
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 1;
        regPanel.add(nicLabel, gbc);

        JTextField nicField = new JTextField(15);
        gbc.gridx = 1; gbc.gridy = 4; gbc.gridwidth = 1;
        regPanel.add(nicField, gbc);

        JLabel addressLabel = new JLabel("Delivery Address:");
        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 1;
        regPanel.add(addressLabel, gbc);

        JTextField addressField = new JTextField(15);
        gbc.gridx = 1; gbc.gridy = 5; gbc.gridwidth = 1;
        regPanel.add(addressField, gbc);

        JButton submitBtn = new JButton("Submit");
        submitBtn.addActionListener(e -> {
            String name = nameField.getText().trim();
            String username = regUserField.getText().trim();
            String password = new String(regPassField.getPassword()).trim();
            String nic = nicField.getText().trim();
            String address = addressField.getText().trim();

            if (name.isEmpty() || username.isEmpty() || password.isEmpty() || nic.isEmpty() || address.isEmpty()) {
                JOptionPane.showMessageDialog(regPanel, "Please fill in all fields.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            // Create database connection for registration
            K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(databaseConfig);
            try {
                Connection connection = dbConn.getConnection();

                if (connection != null) {
                    K2639217_Customer registered = authService.registerCustomer(connection, nic, name, username, username, address, password, password);
                    if (registered != null) {
                        JOptionPane.showMessageDialog(regPanel, "Registration successful! Please login.", "Success", JOptionPane.INFORMATION_MESSAGE);
                        showLoginScreen();
                    } else {
                        JOptionPane.showMessageDialog(regPanel, "Registration failed. Check that NIC/email are unique and password meets requirements.", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(regPanel, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        regPanel.add(submitBtn, gbc);

        JButton backBtn = new JButton("Back");
        backBtn.addActionListener(e -> {
            contentPanel.remove(regPanel);
            showLoginScreen();
        });
        gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        regPanel.add(backBtn, gbc);

        parentPanel.add(regPanel, "register");
        contentPanel.add(regPanel, "register");
        cardLayout.show(contentPanel, "register");
    }

    private void showHomeScreen() {
        JPanel homePanel = new JPanel(new BorderLayout());
        homePanel.setBackground(Color.WHITE);

        // Toolbar
        JPanel toolbar = new JPanel();
        toolbar.setBackground(new Color(0x16804B));
        toolbar.setPreferredSize(new Dimension(100, 40));

        JButton inventoryBtn = new JButton("Inventory");
        inventoryBtn.addActionListener(e -> showInventoryScreen());
        toolbar.add(inventoryBtn);

        homePanel.add(toolbar, BorderLayout.NORTH);

        // Welcome message
        JLabel welcomeLabel = new JLabel("Welcome, Administrator");
        welcomeLabel.setFont(new Font("Arial", Font.BOLD, 18));
        welcomeLabel.setForeground(new Color(0x16804B));
        homePanel.add(welcomeLabel, BorderLayout.CENTER);

        contentPanel.add(homePanel, "home");
        cardLayout.show(contentPanel, "home");
    }

    private void showInventoryScreen() {
        SwingWorker<K2639217_InventoryPanel, Void> inventoryWorker = new SwingWorker<K2639217_InventoryPanel, Void>() {
            @Override
            protected K2639217_InventoryPanel doInBackground() throws Exception {
                return new K2639217_InventoryPanel(
                        productRepository,
                        inventoryService,
                        productService,
                        authService
                );
            }

            @Override
            protected void done() {
                try {
                    K2639217_InventoryPanel inventoryPanel = get();
                    if (inventoryPanel != null) {
                        contentPanel.removeAll();
                        contentPanel.add(inventoryPanel, "inventory");
                        contentPanel.revalidate();
                        contentPanel.repaint();
                        cardLayout.show(contentPanel, "inventory");
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(mainFrame,
                            "Failed to load inventory screen: " + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                    e.printStackTrace();
                }
            }
        };
        inventoryWorker.execute();
    }
}