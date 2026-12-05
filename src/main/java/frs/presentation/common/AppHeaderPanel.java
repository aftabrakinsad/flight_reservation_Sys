package frs.presentation.common;

import frs.business.control.AuthController;
import frs.business.domain.User;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.ZoneId;

/** Shared top bar (app name, role badge, logout) reused by every role's dashboard. */
public class AppHeaderPanel extends JPanel {
    public AppHeaderPanel(User user, AuthController authController, Runnable onLogout) {
        super(new BorderLayout());
        setBackground(Theme.PRIMARY_DARK);
        setBorder(new EmptyBorder(16, 24, 16, 24));

        JLabel appName = new JLabel("✈  SkyBook");
        appName.setFont(Theme.FONT_HEADER);
        appName.setForeground(Color.WHITE);
        add(appName, BorderLayout.WEST);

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

        JLabel clock = new JLabel("All flights use " + ZoneId.systemDefault().getId() + " time");
        clock.setForeground(Color.WHITE);
        clock.setFont(Theme.FONT_LABEL);
        clock.setToolTipText("Departure and arrival use the same computer clock for every airport.");
        rightSide.add(clock);
        rightSide.add(roleBadge);
        rightSide.add(logoutButton);
        add(rightSide, BorderLayout.EAST);
    }
}
