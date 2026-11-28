package frs.data.db;

import frs.business.domain.Role;
import frs.data.dao.CustomerDAO;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteUserDAO;
import frs.data.dao.UserDAO;
import frs.util.PasswordUtil;

import java.sql.SQLException;
import java.sql.Statement;

/**
 * Seeds a handful of demo accounts on first run so the app is demoable
 * without manual data entry. Each functional-requirement PR extends this
 * with the sample data it needs (flights, promotions, etc.).
 */
public final class DataSeeder {
    private DataSeeder() {}

    public static void seedIfEmpty() {
        UserDAO userDAO = new SQLiteUserDAO();
        CustomerDAO customerDAO = new SQLiteCustomerDAO();

        if (!isUsersTableEmpty()) {
            return;
        }

        seedUser(userDAO, customerDAO, "admin", "admin123", Role.ADMIN, "System Administrator", "admin@flightres.local");
        seedUser(userDAO, customerDAO, "agent1", "agent123", Role.AGENT, "Alice Agent", "agent1@flightres.local");
        seedUser(userDAO, customerDAO, "agent2", "agent123", Role.AGENT, "Bob Agent", "agent2@flightres.local");
        seedUser(userDAO, customerDAO, "cust1", "cust123", Role.CUSTOMER, "Carol Customer", "cust1@flightres.local");
        seedUser(userDAO, customerDAO, "cust2", "cust123", Role.CUSTOMER, "Dave Customer", "cust2@flightres.local");
        seedUser(userDAO, customerDAO, "cust3", "cust123", Role.CUSTOMER, "Eve Customer", "cust3@flightres.local");
    }

    private static void seedUser(UserDAO userDAO, CustomerDAO customerDAO, String username, String password,
                                  Role role, String fullName, String email) {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash(password, salt);
        var user = userDAO.insert(username, hash, salt, role, fullName, email);
        if (role == Role.CUSTOMER) {
            customerDAO.insert(user.getId(), fullName, email, null, null, null);
        }
    }

    private static boolean isUsersTableEmpty() {
        try (Statement st = DatabaseManager.getInstance().getConnection().createStatement()) {
            var rs = st.executeQuery("SELECT COUNT(*) AS c FROM users");
            rs.next();
            return rs.getInt("c") == 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to check users table", e);
        }
    }
}
