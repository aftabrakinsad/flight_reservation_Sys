package frs.presentation;

import frs.app.SessionManager;
import frs.business.control.AircraftController;
import frs.business.control.AirportController;
import frs.business.control.AuthController;
import frs.business.control.BookingController;
import frs.business.control.CustomerController;
import frs.business.control.FlightManagementController;
import frs.business.control.FlightSearchController;
import frs.business.control.PaymentController;
import frs.business.control.PromotionController;
import frs.business.domain.Promotion;
import frs.business.domain.Role;
import frs.business.domain.User;
import frs.presentation.admin.AdminDashboard;
import frs.presentation.agent.AgentDashboard;
import frs.presentation.auth.LoginPanel;
import frs.presentation.customer.CustomerDashboardPanel;

import javax.swing.*;
import java.awt.*;

/**
 * Root window. Holds a CardLayout with exactly two cards: LOGIN and APP.
 * On successful login the APP card's content is rebuilt based on the
 * logged-in user's role: CustomerDashboardPanel, AgentDashboard or AdminDashboard.
 */
public class MainFrame extends JFrame {
    private static final String CARD_LOGIN = "LOGIN";
    private static final String CARD_APP = "APP";

    private boolean noticePending;
    private final Timer monthTimer = new Timer(30_000, e -> checkMonth());
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel rootPanel = new JPanel(cardLayout);
    private final JPanel appContainer = new JPanel(new BorderLayout());
    private final AuthController authController;
    private final FlightSearchController flightSearchController;
    private final BookingController bookingController;
    private final PaymentController paymentController;
    private final PromotionController promotionController;
    private final CustomerController customerController;
    private final FlightManagementController flightManagementController;
    private final AircraftController aircraftController;
    private final AirportController airportController;

    public MainFrame(AuthController authController, FlightSearchController flightSearchController,
                      BookingController bookingController, PaymentController paymentController,
                      PromotionController promotionController, CustomerController customerController,
                      FlightManagementController flightManagementController, AircraftController aircraftController,
                      AirportController airportController) {
        super("Flight Reservation System");
        this.authController = authController;
        this.flightSearchController = flightSearchController;
        this.bookingController = bookingController;
        this.paymentController = paymentController;
        this.promotionController = promotionController;
        this.customerController = customerController;
        this.flightManagementController = flightManagementController;
        this.aircraftController = aircraftController;
        this.airportController = airportController;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 650);
        setLocationRelativeTo(null);

        LoginPanel loginPanel = new LoginPanel(authController, this::onLoginSuccess);
        rootPanel.add(loginPanel, CARD_LOGIN);
        rootPanel.add(appContainer, CARD_APP);

        setContentPane(rootPanel);
        cardLayout.show(rootPanel, CARD_LOGIN);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        monthTimer.start();
    }

    @Override
    public void removeNotify() {
        monthTimer.stop();
        super.removeNotify();
    }

    private void checkMonth() {
        if (promotionController.refreshMonth()) noticePending = true;
        // Defer the popup during checkout, but keep the draw and banner current.
        if (!noticePending || !isActive()) return;
        noticePending = false;
        User user = SessionManager.getInstance().getCurrentUser();
        if (user != null && user.getRole() == Role.CUSTOMER) {
            promotionController.checkMonthlyPromotionForNotice().ifPresent(this::showPromotionNotice);
        }
    }

    private void onLoginSuccess(User user) {
        promotionController.refreshMonth();
        noticePending = false;
        appContainer.removeAll();
        JPanel dashboard = switch (user.getRole()) {
            case CUSTOMER -> new CustomerDashboardPanel(user, authController, flightSearchController,
                    bookingController, paymentController, promotionController, customerController, this::onLogout);
            case AGENT -> new AgentDashboard(user, authController, flightSearchController, bookingController,
                    paymentController, promotionController, customerController, flightManagementController,
                    airportController, this::onLogout);
            case ADMIN -> new AdminDashboard(user, authController, flightManagementController, aircraftController,
                    airportController, this::onLogout);
        };
        appContainer.add(dashboard, BorderLayout.CENTER);
        appContainer.revalidate();
        appContainer.repaint();
        cardLayout.show(rootPanel, CARD_APP);

        // The monthly promotion is a customer-facing perk (FR 3.7): shown once per month, to a
        // signed-in customer, never at raw app startup to whoever happens to launch the jar.
        if (user.getRole() == Role.CUSTOMER) {
            promotionController.checkMonthlyPromotionForNotice().ifPresent(this::showPromotionNotice);
        }
    }

    private void showPromotionNotice(Promotion promo) {
        JOptionPane.showMessageDialog(this,
                promo.getTitle() + "\n" + promo.getDescription() + "\nUse code " + promo.getCode()
                        + " for " + promo.getDiscountPercent() + "% off!",
                "This Month's Promotion", JOptionPane.INFORMATION_MESSAGE);
    }

    private void onLogout() {
        appContainer.removeAll();
        cardLayout.show(rootPanel, CARD_LOGIN);
    }
}
