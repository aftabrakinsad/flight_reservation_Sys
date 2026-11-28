package frs.app;

import frs.business.domain.Customer;
import frs.business.domain.User;

public final class SessionManager {
    private static final SessionManager INSTANCE = new SessionManager();

    private User currentUser;
    private Customer currentCustomer; // populated when currentUser's role is CUSTOMER

    private SessionManager() {}

    public static SessionManager getInstance() { return INSTANCE; }

    public void login(User user, Customer customer) {
        this.currentUser = user;
        this.currentCustomer = customer;
    }

    public void logout() {
        this.currentUser = null;
        this.currentCustomer = null;
    }

    public User getCurrentUser() { return currentUser; }
    public Customer getCurrentCustomer() { return currentCustomer; }
    public boolean isLoggedIn() { return currentUser != null; }
}
