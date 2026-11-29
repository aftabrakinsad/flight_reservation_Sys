package frs.presentation.customer;

import frs.app.SessionManager;
import frs.business.control.AuthController;
import frs.business.control.BookingController;
import frs.business.control.CustomerController;
import frs.business.control.FlightSearchController;
import frs.business.control.PaymentController;
import frs.business.control.PromotionController;
import frs.business.domain.User;
import frs.presentation.common.AppHeaderPanel;
import frs.presentation.common.Theme;

import javax.swing.*;
import java.awt.*;

/** Role-specific dashboard for Customer: search/book flights, manage reservations, edit profile. */
public class CustomerDashboardPanel extends JPanel {
    public CustomerDashboardPanel(User user, AuthController authController, FlightSearchController flightSearchController,
                                   BookingController bookingController, PaymentController paymentController,
                                   PromotionController promotionController, CustomerController customerController,
                                   Runnable onLogout) {
        setLayout(new BorderLayout());
        setBackground(Color.WHITE);

        add(new AppHeaderPanel(user, authController, onLogout), BorderLayout.NORTH);

        var customer = SessionManager.getInstance().getCurrentCustomer();
        if (customer == null) {
            JLabel error = new JLabel("No customer profile is linked to this account.", SwingConstants.CENTER);
            error.setFont(Theme.FONT_BODY);
            error.setForeground(Theme.MUTED_TEXT);
            add(error, BorderLayout.CENTER);
            return;
        }

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD, 13f));

        MyReservationsPanel reservationsPanel = new MyReservationsPanel(bookingController, flightSearchController,
                paymentController, customer.getId());
        tabs.addTab("Search Flights", new FlightSearchPanel(flightSearchController, bookingController,
                paymentController, promotionController, customer.getId(), user.getId()));
        tabs.addTab("My Reservations", reservationsPanel);
        tabs.addTab("My Profile", new CustomerProfilePanel(customerController, customer));

        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() == reservationsPanel) {
                reservationsPanel.refresh();
            }
        });

        add(tabs, BorderLayout.CENTER);
    }
}
