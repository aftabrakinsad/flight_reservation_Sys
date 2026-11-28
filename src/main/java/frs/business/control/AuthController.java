package frs.business.control;

import frs.app.SessionManager;
import frs.business.domain.Customer;
import frs.business.domain.User;
import frs.data.dao.CustomerDAO;
import frs.data.dao.UserDAO;
import frs.util.PasswordUtil;

import java.util.Optional;

public class AuthController {
    private final UserDAO userDAO;
    private final CustomerDAO customerDAO;

    public AuthController(UserDAO userDAO, CustomerDAO customerDAO) {
        this.userDAO = userDAO;
        this.customerDAO = customerDAO;
    }

    /**
     * Returns the authenticated user, or empty if the credentials are invalid.
     */
    public Optional<User> login(String username, String password) {
        Optional<User> userOpt = userDAO.findByUsername(username);
        if (userOpt.isEmpty()) {
            return Optional.empty();
        }
        User user = userOpt.get();
        if (!PasswordUtil.matches(password, user.getSalt(), user.getPasswordHash())) {
            return Optional.empty();
        }
        Customer customer = customerDAO.findByUserId(user.getId()).orElse(null);
        SessionManager.getInstance().login(user, customer);
        return Optional.of(user);
    }

    public void logout() {
        SessionManager.getInstance().logout();
    }
}
