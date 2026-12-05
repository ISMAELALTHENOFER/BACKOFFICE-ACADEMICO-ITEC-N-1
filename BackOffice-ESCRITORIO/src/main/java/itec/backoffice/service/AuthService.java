package itec.backoffice.service;

import itec.backoffice.model.User;

public interface AuthService {

    /** Returns the authenticated user or throws {@link AuthException} with a user-facing message. */
    User login(String username, String password);
}
