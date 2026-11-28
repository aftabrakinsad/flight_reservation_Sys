package frs.presentation.auth;

import frs.business.control.AuthController;
import frs.business.domain.User;

import javax.swing.*;
import java.awt.*;
import java.util.Optional;
import java.util.function.Consumer;

public class LoginPanel extends JPanel {
    public LoginPanel(AuthController authController, Consumer<User> onLoginSuccess) {
        setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLabel = new JLabel("Flight Reservation System", SwingConstants.CENTER);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        add(titleLabel, gbc);

        JTextField usernameField = new JTextField(16);
        JPasswordField passwordField = new JPasswordField(16);
        JLabel errorLabel = new JLabel(" ");
        errorLabel.setForeground(Color.RED);

        gbc.gridwidth = 1;
        gbc.gridy = 1; gbc.gridx = 0; add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; add(usernameField, gbc);
        gbc.gridy = 2; gbc.gridx = 0; add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; add(passwordField, gbc);

        JButton loginButton = new JButton("Login");
        gbc.gridy = 3; gbc.gridx = 0; gbc.gridwidth = 2;
        add(loginButton, gbc);
        gbc.gridy = 4;
        add(errorLabel, gbc);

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
    }
}
