package frs.business.control;

import frs.app.SessionManager;
import frs.business.domain.Customer;
import frs.business.domain.Role;
import frs.business.domain.User;
import frs.data.dao.CustomerDAO;
import frs.data.dao.UserDAO;
import frs.data.db.TransactionManager;
import frs.util.PasswordUtil;
import frs.util.Validation;

import java.util.Optional;
import java.util.regex.Pattern;

public class AuthController {
    public static final int MIN_PASSWORD_LENGTH = 6;
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{3,30}$");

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

    /**
     * Self-service sign-up for a new Customer: creates the login account and its linked
     * customer profile together, so a failure part-way leaves neither behind. Does not sign
     * the user in; the caller does that with {@link #login}.
     *
     * @throws IllegalArgumentException with a user-facing message if any field is invalid
     *                                  or the username is already taken
     */
    public User registerCustomer(String username, String password, String fullName, String email,
                                 String phone, String address) {
        String cleanUsername = username == null ? "" : username.trim();
        String cleanName = fullName == null ? "" : fullName.trim();
        String cleanEmail = email == null ? "" : email.trim();
        String cleanPhone = phone == null ? "" : phone.trim();
        String cleanAddress = address == null ? "" : address.trim();

        if (!USERNAME_PATTERN.matcher(cleanUsername).matches()) {
            throw new IllegalArgumentException("Username must be 3-30 letters, digits, '.', '_' or '-'.");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (Validation.isBlank(cleanName)) {
            throw new IllegalArgumentException("Full name is required.");
        }
        if (!Validation.isValidEmail(cleanEmail)) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (!cleanPhone.isEmpty() && !Validation.isValidPhone(cleanPhone)) {
            throw new IllegalArgumentException("Phone is not valid.");
        }

        return TransactionManager.inTransaction(() -> {
            if (userDAO.findByUsername(cleanUsername).isPresent()) {
                throw new IllegalArgumentException("That username is already taken.");
            }
            String salt = PasswordUtil.generateSalt();
            User user = userDAO.insert(cleanUsername, PasswordUtil.hash(password, salt), salt, Role.CUSTOMER,
                    cleanName, cleanEmail);
            customerDAO.insert(user.getId(), cleanName, cleanEmail, blankToNull(cleanPhone), blankToNull(cleanAddress), null);
            return user;
        });
    }

    private static String blankToNull(String value) {
        return value.isEmpty() ? null : value;
    }
}
