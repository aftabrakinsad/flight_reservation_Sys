package frs.business.control;

import frs.app.SessionManager;
import frs.business.domain.AuthorizationException;
import frs.business.domain.Role;
import frs.business.domain.User;

/** Session checks shared by the application controllers. */
final class AccessControl {
    private AccessControl() {}

    static void requireRole(Role required) {
        User user = SessionManager.getInstance().getCurrentUser();
        if (user == null || user.getRole() != required) {
            throw new AuthorizationException("Only " + required.name() + " can perform this action.");
        }
    }

    static User requireUser() {
        User user = SessionManager.getInstance().getCurrentUser();
        if (user == null) throw new AuthorizationException("Please sign in.");
        return user;
    }

    static void requireStaff() {
        Role role = requireUser().getRole();
        if (role != Role.AGENT && role != Role.ADMIN) {
            throw new AuthorizationException("Staff access required.");
        }
    }

    static void requireCustomerAccess(int customerId) {
        User user = requireUser();
        if (user.getRole() == Role.CUSTOMER) {
            var customer = SessionManager.getInstance().getCurrentCustomer();
            if (customer == null || customer.getId() != customerId) {
                throw new AuthorizationException("You can only access your own reservations.");
            }
        } else {
            requireStaff();
        }
    }
}
