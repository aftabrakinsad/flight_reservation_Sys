package frs.presentation.customer;

import frs.app.SessionManager;
import frs.business.control.AuthController;
import frs.business.control.BookingController;
import frs.business.control.CustomerController;
import frs.business.control.FlightSearchController;
import frs.business.control.PaymentController;
import frs.business.control.PromotionController;
import frs.business.domain.User;
import frs.presentation.common.DashboardView;
import frs.presentation.common.Theme;

import javax.swing.*;
import java.awt.BorderLayout;

/** Role-specific dashboard for Customer: search/book flights, manage reservations, edit profile. */
public class CustomerDashboardPanel extends DashboardView {
    public CustomerDashboardPanel(User user, AuthController authController, FlightSearchController flightSearchController,
                                   BookingController bookingController, PaymentController paymentController,
                                   PromotionController promotionController, CustomerController customerController,
                                   Runnable onLogout) {
        super(user, authController, onLogout);

        var customer = SessionManager.getInstance().getCurrentCustomer();
        if (customer == null) {
            JLabel error = new JLabel("No customer profile is linked to this account.", SwingConstants.CENTER);
            error.setFont(Theme.FONT_BODY);
            error.setForeground(Theme.MUTED_TEXT);
            remove(tabs); // DashboardView already placed the (still empty) tab pane at CENTER
            add(error, BorderLayout.CENTER);
            return;
        }

        addTab("Search Flights", new FlightSearchPanel(flightSearchController, bookingController,
                paymentController, promotionController, customer.getId(), user.getId()));
        addTab("My Reservations", new MyReservationsPanel(bookingController, flightSearchController,
                paymentController, customer.getId()));
        addTab("My Profile", new CustomerProfilePanel(customerController, customer));
    }
}
