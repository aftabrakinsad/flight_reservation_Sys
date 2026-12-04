package frs.presentation.auth;

import frs.business.control.AuthController;
import frs.business.domain.User;
import frs.presentation.common.GradientPanel;
import frs.presentation.common.RoundedPanel;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Optional;
import java.util.function.Consumer;

public class LoginPanel extends GradientPanel {
    public LoginPanel(AuthController authController, Consumer<User> onLoginSuccess) {
        super(new GridBagLayout(), Theme.PRIMARY_DARK, Theme.PRIMARY);

        RoundedPanel card = new RoundedPanel(new GridBagLayout(), 24, Theme.SURFACE);
        card.setBorder(new EmptyBorder(36, 44, 30, 44));
        card.setPreferredSize(new Dimension(380, 480));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 0, 6, 0);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;

        JLabel badge = new JLabel("✈", SwingConstants.CENTER); // airplane glyph
        badge.setFont(badge.getFont().deriveFont(36f));
        badge.setForeground(Theme.PRIMARY);
        badge.setAlignmentX(Component.CENTER_ALIGNMENT);
        gbc.gridy = 0;
        card.add(badge, gbc);

        JLabel titleLabel = new JLabel("SkyBook", SwingConstants.CENTER);
        titleLabel.setFont(Theme.FONT_TITLE);
        titleLabel.setForeground(Theme.PRIMARY_DARK);
        gbc.gridy = 1;
        card.add(titleLabel, gbc);

        JLabel subtitleLabel = new JLabel("Sign in to manage your bookings", SwingConstants.CENTER);
        subtitleLabel.setFont(Theme.FONT_SUBTITLE);
        subtitleLabel.setForeground(Theme.MUTED_TEXT);
        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 18, 0);
        card.add(subtitleLabel, gbc);

        JLabel usernameLabel = new JLabel("Username");
        usernameLabel.setFont(Theme.FONT_LABEL);
        gbc.insets = new Insets(4, 0, 2, 0);
        gbc.gridy = 3;
        card.add(usernameLabel, gbc);

        JTextField usernameField = new JTextField();
        usernameField.putClientProperty("JComponent.minimumWidth", 0);
        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 10, 0);
        card.add(usernameField, gbc);

        JLabel passwordLabel = new JLabel("Password");
        passwordLabel.setFont(Theme.FONT_LABEL);
        gbc.gridy = 5;
        gbc.insets = new Insets(4, 0, 2, 0);
        card.add(passwordLabel, gbc);

        JPasswordField passwordField = new JPasswordField();
        gbc.gridy = 6;
        gbc.insets = new Insets(0, 0, 4, 0);
        card.add(passwordField, gbc);

        JLabel errorLabel = new JLabel(" ", SwingConstants.CENTER);
        errorLabel.setForeground(new Color(0xD64545));
        errorLabel.setFont(Theme.FONT_LABEL);
        gbc.gridy = 7;
        gbc.insets = new Insets(0, 0, 10, 0);
        card.add(errorLabel, gbc);

        JButton loginButton = new JButton("Sign In");
        loginButton.putClientProperty("JButton.buttonType", "roundRect");
        loginButton.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD, 14f));
        loginButton.setBackground(Theme.PRIMARY);
        loginButton.setForeground(Color.WHITE);
        loginButton.setFocusPainted(false);
        loginButton.setPreferredSize(new Dimension(0, 38));
        gbc.gridy = 8;
        gbc.insets = new Insets(6, 0, 0, 0);
        card.add(loginButton, gbc);

        JButton signUpButton = new JButton("New customer? Create an account");
        signUpButton.setBorderPainted(false);
        signUpButton.setContentAreaFilled(false);
        signUpButton.setFocusPainted(false);
        signUpButton.setForeground(Theme.PRIMARY);
        signUpButton.setFont(Theme.FONT_LABEL);
        signUpButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        gbc.gridy = 9;
        gbc.insets = new Insets(10, 0, 0, 0);
        card.add(signUpButton, gbc);

        add(card);

        Runnable attemptLogin = () -> {
            String username = usernameField.getText().trim();
            String password = new String(passwordField.getPassword());
            Optional<User> user = authController.login(username, password);
            if (user.isPresent()) {
                errorLabel.setText(" ");
                passwordField.setText("");
                onLoginSuccess.accept(user.get());
            } else {
                errorLabel.setText("Invalid username or password");
            }
        };

        loginButton.addActionListener(e -> attemptLogin.run());
        passwordField.addActionListener(e -> attemptLogin.run());

        // A new account signs straight in, so the customer lands on their dashboard.
        signUpButton.addActionListener(e -> {
            SignUpDialog dialog = new SignUpDialog(SwingUtilities.getWindowAncestor(this), authController);
            dialog.setVisible(true);
            if (dialog.isCreated()) {
                Optional<User> user = authController.login(dialog.getUsername(), dialog.takePassword());
                if (user.isPresent()) {
                    errorLabel.setText(" ");
                    onLoginSuccess.accept(user.get());
                } else {
                    usernameField.setText(dialog.getUsername());
                    errorLabel.setText("Account created. Please sign in.");
                }
            }
        });
    }
}
