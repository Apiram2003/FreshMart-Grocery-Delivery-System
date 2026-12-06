package com.freshmart;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;

public class K2639217_Main {

    public static void main(String[] args) {

        FlatLightLaf.setup();

        SwingUtilities.invokeLater(() -> {
            createApplication();
        });
    }

    private static void createApplication() {

        JFrame frame = new JFrame(
                "FreshMart Grocery Delivery System"
        );

        frame.setSize(1000, 650);
        frame.setDefaultCloseOperation(
                JFrame.EXIT_ON_CLOSE
        );
        frame.setLocationRelativeTo(null);

        JPanel panel = new JPanel();
        panel.setLayout(new GridBagLayout());
        panel.setBackground(Color.WHITE);

        JLabel title = new JLabel(
                "Welcome to FreshMart"
        );

        title.setFont(
                new Font("Segoe UI", Font.BOLD, 32)
        );

        title.setForeground(
                new Color(22, 128, 75)
        );

        panel.add(title);

        frame.add(panel);
        frame.setVisible(true);
    }
}