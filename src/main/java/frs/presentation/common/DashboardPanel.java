package frs.presentation.common;

import frs.business.control.AuthController;
import frs.business.domain.User;

import javax.swing.*;
import java.awt.*;

/**
 * Placeholder post-login screen shown for every role until each role's
 * feature PR replaces it with its own tabbed dashboard (search/booking for
 * Customer, customer/reservation management for Agent, flight management
 * for Admin).
 */
public class DashboardPanel extends JPanel {
    public DashboardPanel(User user, AuthController authController, Runnable onLogout) {
        setLayout(new BorderLayout());

        JLabel welcome = new JLabel("Welcome, " + user.getFullName() + " (" + user.getRole() + ")", SwingConstants.CENTER);
        welcome.setFont(welcome.getFont().deriveFont(18f));
        add(welcome, BorderLayout.CENTER);

        JButton logoutButton = new JButton("Logout");
        logoutButton.addActionListener(e -> {
            authController.logout();
            onLogout.run();
        });
        JPanel bottom = new JPanel();
        bottom.add(logoutButton);
        add(bottom, BorderLayout.SOUTH);
    }
}
