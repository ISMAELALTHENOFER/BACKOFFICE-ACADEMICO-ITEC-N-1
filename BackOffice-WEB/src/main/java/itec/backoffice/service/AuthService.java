package itec.backoffice.service;

public interface AuthService {

    /**
     * Validates the credentials and returns a signed session token.
     *
     * @throws itec.backoffice.service.InvalidCredentialsException unknown user or wrong password
     * @throws org.springframework.security.access.AccessDeniedException inactive user or user without roles
     */
    String login(String username, String password);
}
