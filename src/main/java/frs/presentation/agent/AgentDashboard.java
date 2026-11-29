package frs.presentation.agent;

import frs.business.control.AirportController;
import frs.business.control.AuthController;
import frs.business.control.BookingController;
import frs.business.control.CustomerController;
import frs.business.control.FlightManagementController;
import frs.business.control.FlightSearchController;
import frs.business.control.PaymentController;
import frs.business.control.PromotionController;
import frs.business.domain.Customer;
import frs.business.domain.User;
import frs.presentation.admin.ScheduleView;
import frs.presentation.common.DashboardView;
import frs.presentation.common.Theme;
import frs.presentation.customer.FlightSearchPanel;

import javax.swing.*;
import java.awt.*;

/** Role-specific dashboard for Agent: manage customers, book on their behalf, manage all reservations, view schedules. */
public class AgentDashboard extends DashboardView {
    private final JPanel bookForCustomerContainer = new JPanel(new BorderLayout());
    private final FlightSearchController flightSearchController;
    private final BookingController bookingController;
    private final PaymentController paymentController;
    private final PromotionController promotionController;
    private final User agentUser;

    public AgentDashboard(User user, AuthController authController, FlightSearchController flightSearchController,
                           BookingController bookingController, PaymentController paymentController,
                           PromotionController promotionController, CustomerController customerController,
                           FlightManagementController flightManagementController, AirportController airportController,
                           Runnable onLogout) {
        super(user, authController, onLogout);
        this.flightSearchController = flightSearchController;
        this.bookingController = bookingController;
        this.paymentController = paymentController;
        this.promotionController = promotionController;
        this.agentUser = user;

        CustomerManagementView customersView = new CustomerManagementView(customerController);
        customersView.setOnBookForCustomer(this::showBookingFor);
        showNoCustomerSelected();

        addTab("Customers", customersView);
        addTab("Book for Customer", bookForCustomerContainer);
        addTab("Reservations", new AgentReservationsView(bookingController, flightSearchController, paymentController, customerController));
        addTab("Schedules", new ScheduleView(flightManagementController, airportController));
    }

    private void showNoCustomerSelected() {
        bookForCustomerContainer.removeAll();
        JLabel label = new JLabel("Select a customer on the Customers tab, then click \"Book for this customer\".",
                SwingConstants.CENTER);
        label.setFont(Theme.FONT_BODY);
        label.setForeground(Theme.MUTED_TEXT);
        bookForCustomerContainer.setBackground(Color.WHITE);
        bookForCustomerContainer.add(label, BorderLayout.CENTER);
        bookForCustomerContainer.revalidate();
        bookForCustomerContainer.repaint();
    }

    private void showBookingFor(Customer customer) {
        bookForCustomerContainer.removeAll();
        FlightSearchPanel panel = new FlightSearchPanel(flightSearchController, bookingController, paymentController,
                promotionController, customer.getId(), agentUser.getId(), customer::getFullName);
        bookForCustomerContainer.add(panel, BorderLayout.CENTER);
        bookForCustomerContainer.revalidate();
        bookForCustomerContainer.repaint();
        tabs.setSelectedComponent(bookForCustomerContainer);
    }
}
