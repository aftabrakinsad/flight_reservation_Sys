package frs;

import frs.business.control.AuthController;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteUserDAO;
import frs.data.db.DatabaseManager;
import frs.data.db.DataSeeder;
import frs.presentation.MainFrame;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        DatabaseManager.getInstance(); // triggers schema initialization
        DataSeeder.seedIfEmpty();

        AuthController authController = new AuthController(new SQLiteUserDAO(), new SQLiteCustomerDAO());

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame(authController);
            frame.setVisible(true);
        });
    }
}
