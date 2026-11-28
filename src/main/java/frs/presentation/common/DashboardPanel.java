package frs.presentation.common;

import frs.business.control.AuthController;
import frs.business.domain.User;

import javax.swing.*;
import java.awt.*;

/**
 * Placeholder post-login screen shown for Agent/Admin until their own
 * feature PRs (Customer Management, Flight Management) replace it with a
 * real tabbed dashboard, the way CustomerDashboardPanel now does for Customer.
 */
public class DashboardPanel extends JPanel {
    public DashboardPanel(User user, AuthController authController, Runnable onLogout) {
        setLayout(new BorderLayout());
        setBackground(Color.WHITE);

        add(new AppHeaderPanel(user, authController, onLogout), BorderLayout.NORTH);

        JLabel welcome = new JLabel("Welcome back, " + user.getFullName(), SwingConstants.CENTER);
        welcome.setFont(Theme.FONT_BODY.deriveFont(Font.PLAIN, 20f));
        welcome.setForeground(Theme.MUTED_TEXT);
        add(welcome, BorderLayout.CENTER);
    }
}
