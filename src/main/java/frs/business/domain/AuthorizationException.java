package frs.business.domain;

/** Thrown when the currently signed-in user's role doesn't permit the requested action. */
public class AuthorizationException extends RuntimeException {
    public AuthorizationException(String message) {
        super(message);
    }
}
