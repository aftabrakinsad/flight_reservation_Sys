package frs.presentation.common;

import frs.business.control.AuthController;
import frs.business.domain.User;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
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
        setBackground(Color.WHITE);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.PRIMARY_DARK);
        header.setBorder(new EmptyBorder(16, 24, 16, 24));

        JLabel appName = new JLabel("✈  SkyBook");
        appName.setFont(Theme.FONT_HEADER);
        appName.setForeground(Color.WHITE);
        header.add(appName, BorderLayout.WEST);

        JPanel rightSide = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        rightSide.setOpaque(false);

        JLabel roleBadge = new JLabel(user.getRole().name());
        roleBadge.setOpaque(true);
        roleBadge.setBackground(Theme.ACCENT);
        roleBadge.setForeground(Theme.PRIMARY_DARK);
        roleBadge.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD, 12f));
        roleBadge.setBorder(new EmptyBorder(4, 10, 4, 10));

        JButton logoutButton = new JButton("Logout");
        logoutButton.putClientProperty("JButton.buttonType", "roundRect");
        logoutButton.setFocusPainted(false);
        logoutButton.addActionListener(e -> {
            authController.logout();
            onLogout.run();
        });

        rightSide.add(roleBadge);
        rightSide.add(logoutButton);
        header.add(rightSide, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);

        JLabel welcome = new JLabel("Welcome back, " + user.getFullName(), SwingConstants.CENTER);
        welcome.setFont(Theme.FONT_BODY.deriveFont(Font.PLAIN, 20f));
        welcome.setForeground(Theme.MUTED_TEXT);
        add(welcome, BorderLayout.CENTER);
    }
}
