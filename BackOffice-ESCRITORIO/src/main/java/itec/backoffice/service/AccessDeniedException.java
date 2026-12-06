package itec.backoffice.service;

/** The logged-in user's roles do not allow the operation. */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
