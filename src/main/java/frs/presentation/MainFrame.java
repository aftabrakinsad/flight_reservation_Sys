package frs.presentation;

import frs.business.control.AuthController;
import frs.business.domain.User;
import frs.presentation.auth.LoginPanel;
import frs.presentation.common.DashboardPanel;

import javax.swing.*;
import java.awt.*;

/**
 * Root window. Holds a CardLayout with exactly two cards: LOGIN and APP.
 * On successful login the APP card's content is rebuilt based on the
 * logged-in user's role (see DashboardPanel for the current placeholder).
 */
public class MainFrame extends JFrame {
    private static final String CARD_LOGIN = "LOGIN";
    private static final String CARD_APP = "APP";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel rootPanel = new JPanel(cardLayout);
    private final JPanel appContainer = new JPanel(new BorderLayout());
    private final AuthController authController;

    public MainFrame(AuthController authController) {
        super("Flight Reservation System");
        this.authController = authController;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 600);
        setLocationRelativeTo(null);

        LoginPanel loginPanel = new LoginPanel(authController, this::onLoginSuccess);
        rootPanel.add(loginPanel, CARD_LOGIN);
        rootPanel.add(appContainer, CARD_APP);

        setContentPane(rootPanel);
        cardLayout.show(rootPanel, CARD_LOGIN);
    }

    private void onLoginSuccess(User user) {
        appContainer.removeAll();
        appContainer.add(new DashboardPanel(user, authController, this::onLogout), BorderLayout.CENTER);
        appContainer.revalidate();
        appContainer.repaint();
        cardLayout.show(rootPanel, CARD_APP);
    }

    private void onLogout() {
        cardLayout.show(rootPanel, CARD_LOGIN);
    }
}
