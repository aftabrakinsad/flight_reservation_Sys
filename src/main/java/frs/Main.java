package frs;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import frs.business.control.AircraftController;
import frs.business.control.AirportController;
import frs.business.control.AuthController;
import frs.business.control.BookingController;
import frs.business.control.CustomerController;
import frs.business.control.FlightManagementController;
import frs.business.control.FlightSearchController;
import frs.business.control.PaymentController;
import frs.business.control.PromotionController;
import frs.business.control.RouteController;
import frs.data.dao.SQLiteAircraftDAO;
import frs.data.dao.SQLiteAirportDAO;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteFlightDAO;
import frs.data.dao.SQLitePaymentDAO;
import frs.data.dao.SQLitePromotionDAO;
import frs.data.dao.SQLiteReservationDAO;
import frs.data.dao.SQLiteRouteDAO;
import frs.data.dao.SQLiteUserDAO;
import frs.data.db.DatabaseManager;
import frs.data.db.DataSeeder;
import frs.presentation.MainFrame;

import javax.swing.*;
import java.time.LocalDateTime;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        applyLookAndFeel();

        DatabaseManager.getInstance(); // triggers schema initialization
        new SQLiteReservationDAO().expireHolds(LocalDateTime.now()); // release any stale holds before anything else touches reservations
        new SQLiteFlightDAO().markDeparted(LocalDateTime.now()); // keep flight status consistent with the clock on every launch
        DataSeeder.seedIfEmpty();

        AuthController authController = new AuthController(new SQLiteUserDAO(), new SQLiteCustomerDAO());
        FlightSearchController flightSearchController =
                new FlightSearchController(new SQLiteFlightDAO(), new SQLiteAirportDAO(), new SQLiteAircraftDAO());
        PromotionController promotionController = new PromotionController(new SQLitePromotionDAO());
        PaymentController paymentController =
                new PaymentController(new SQLitePaymentDAO(), new SQLiteReservationDAO(), new SQLiteFlightDAO());
        BookingController bookingController = new BookingController(new SQLiteReservationDAO(), new SQLiteFlightDAO(),
                new SQLiteAircraftDAO(), promotionController, paymentController);
        CustomerController customerController = new CustomerController(new SQLiteCustomerDAO(), new SQLiteUserDAO());
        FlightManagementController flightManagementController =
                new FlightManagementController(new SQLiteFlightDAO(), new SQLiteAircraftDAO(),
                        new SQLiteReservationDAO(), new SQLiteRouteDAO(), bookingController);
        AircraftController aircraftController =
                new AircraftController(new SQLiteAircraftDAO(), new SQLiteFlightDAO(), new SQLiteReservationDAO());
        AirportController airportController = new AirportController(new SQLiteAirportDAO());
        RouteController routeController =
                new RouteController(new SQLiteRouteDAO(), new SQLiteAirportDAO(), new SQLiteFlightDAO());

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame(authController, flightSearchController, bookingController,
                    paymentController, promotionController, customerController, flightManagementController,
                    aircraftController, airportController, routeController);
            frame.setVisible(true);
        });
    }

    private static void applyLookAndFeel() {
        FlatLaf.setGlobalExtraDefaults(Map.of("@accentColor", "#2F6FED"));
        FlatLightLaf.setup();
        UIManager.put("Button.arc", 10);
        UIManager.put("Component.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("defaultFont", UIManager.getFont("defaultFont").deriveFont(14f));
    }
}
