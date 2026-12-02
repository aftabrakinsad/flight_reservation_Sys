package frs.business.control;

import frs.app.SessionManager;
import frs.business.domain.AuthorizationException;
import frs.business.domain.Role;
import frs.business.domain.User;

/**
 * Checks the currently signed-in user's role before a controller performs a restricted action.
 * Package-private: only the Admin-only controllers in this package need it. Reads the ambient
 * session (frs.app.SessionManager) rather than taking the caller as a parameter -- today, access
 * control was enforced only by which dashboard the UI happened to build (see findings review),
 * never by the controller itself, so any caller could invoke these regardless of role.
 */
final class AccessControl {
    private AccessControl() {}

    static void requireRole(Role required) {
        User user = SessionManager.getInstance().getCurrentUser();
        if (user == null || user.getRole() != required) {
            throw new AuthorizationException("Only " + required.name() + " can perform this action.");
        }
    }
}
