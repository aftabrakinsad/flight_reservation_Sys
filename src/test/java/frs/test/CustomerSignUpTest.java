package frs.test;

import frs.app.SessionManager;
import frs.business.control.AuthController;
import frs.business.domain.Customer;
import frs.business.domain.Role;
import frs.business.domain.User;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteUserDAO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for FR 3.3: a new customer creating their own account. */
class CustomerSignUpTest extends TestDatabaseSupport {
    private final SQLiteUserDAO userDAO = new SQLiteUserDAO();
    private final SQLiteCustomerDAO customerDAO = new SQLiteCustomerDAO();
    private final AuthController authController = new AuthController(userDAO, customerDAO);

    @AfterEach
    void signOut() {
        SessionManager.getInstance().logout();
    }

    @Test
    void newCustomerCanSignUpAndThenSignIn() {
        User created = authController.registerCustomer("  newbie1 ", "secret1", " Nora New ", "nora@example.com",
                "403-555-0199", "1 Test St");

        assertEquals("newbie1", created.getUsername());
        assertEquals(Role.CUSTOMER, created.getRole());
        Customer profile = customerDAO.findByUserId(created.getId()).orElseThrow();
        assertEquals("Nora New", profile.getFullName());
        assertEquals("nora@example.com", profile.getEmail());

        Optional<User> signedIn = authController.login("newbie1", "secret1");
        assertTrue(signedIn.isPresent());
        assertNotNull(SessionManager.getInstance().getCurrentCustomer(), "the session must carry the new profile");
        assertTrue(authController.login("newbie1", "wrong-password").isEmpty());
    }

    @Test
    void optionalFieldsMayBeLeftBlank() {
        User created = authController.registerCustomer("newbie2", "secret1", "Ola Optional", "ola@example.com", "", "");
        Customer profile = customerDAO.findByUserId(created.getId()).orElseThrow();
        assertNull(profile.getPhone());
        assertNull(profile.getAddress());
    }

    @Test
    void duplicateUsernameIsRejectedWithoutCreatingAnything() {
        int customersBefore = customerDAO.findAll().size();
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () ->
                authController.registerCustomer("cust1", "secret1", "Copy Cat", "copy@example.com", "", ""));
        assertEquals("That username is already taken.", e.getMessage());
        assertEquals(customersBefore, customerDAO.findAll().size());
    }

    @Test
    void invalidDetailsAreRejectedWithoutCreatingAnything() {
        int customersBefore = customerDAO.findAll().size();
        assertThrows(IllegalArgumentException.class, () ->
                authController.registerCustomer("ab", "secret1", "Short Name", "s@example.com", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                authController.registerCustomer("has space", "secret1", "Spacey", "sp@example.com", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                authController.registerCustomer("shortpw", "12345", "Short Password", "pw@example.com", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                authController.registerCustomer("noname", "secret1", "   ", "nn@example.com", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                authController.registerCustomer("bademail", "secret1", "Bad Email", "not-an-email", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                authController.registerCustomer("badphone", "secret1", "Bad Phone", "bp@example.com", "abc", ""));
        assertEquals(customersBefore, customerDAO.findAll().size());
        assertTrue(userDAO.findByUsername("bademail").isEmpty());
    }
}
