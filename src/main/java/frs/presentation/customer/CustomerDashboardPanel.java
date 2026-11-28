package frs.presentation.customer;

import frs.app.SessionManager;
import frs.business.control.AuthController;
import frs.business.control.CustomerController;
import frs.business.control.FlightSearchController;
import frs.business.domain.User;
import frs.presentation.common.AppHeaderPanel;
import frs.presentation.common.Theme;

import javax.swing.*;
import java.awt.*;

/**
 * Role-specific dashboard for Customer. Each functional-requirement PR adds
 * one more tab here (My Reservations lands with FR 3.2).
 */
public class CustomerDashboardPanel extends JPanel {
    public CustomerDashboardPanel(User user, AuthController authController, FlightSearchController flightSearchController,
                                   CustomerController customerController, Runnable onLogout) {
        setLayout(new BorderLayout());
        setBackground(Color.WHITE);

        add(new AppHeaderPanel(user, authController, onLogout), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD, 13f));
        tabs.addTab("Search Flights", new FlightSearchPanel(flightSearchController));

        var customer = SessionManager.getInstance().getCurrentCustomer();
        if (customer != null) {
            tabs.addTab("My Profile", new CustomerProfilePanel(customerController, customer));
        }

        add(tabs, BorderLayout.CENTER);
    }
}
