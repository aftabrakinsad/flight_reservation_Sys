package frs;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import frs.business.control.AuthController;
import frs.business.control.CustomerController;
import frs.business.control.FlightSearchController;
import frs.data.dao.SQLiteAirportDAO;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteFlightDAO;
import frs.data.dao.SQLiteUserDAO;
import frs.data.db.DatabaseManager;
import frs.data.db.DataSeeder;
import frs.presentation.MainFrame;

import javax.swing.*;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        applyLookAndFeel();

        DatabaseManager.getInstance(); // triggers schema initialization
        DataSeeder.seedIfEmpty();

        AuthController authController = new AuthController(new SQLiteUserDAO(), new SQLiteCustomerDAO());
        FlightSearchController flightSearchController = new FlightSearchController(new SQLiteFlightDAO(), new SQLiteAirportDAO());
        CustomerController customerController = new CustomerController(new SQLiteCustomerDAO());

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame(authController, flightSearchController, customerController);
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
