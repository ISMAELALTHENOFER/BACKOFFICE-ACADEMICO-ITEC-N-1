package itec.backoffice.service.impl;

import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.UserJpaController;
import itec.backoffice.model.User;
import itec.backoffice.service.AuthException;
import itec.backoffice.service.AuthService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.function.Function;

/** Same rules as the web login: valid BCrypt password, active user, at least one role. */
public class AuthServiceImpl implements AuthService {

    private final Function<String, Optional<User>> findByUsername;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthServiceImpl() {
        // EMF is created lazily on first login so the window opens even if the DB is down
        this(username -> new UserJpaController(Conexion.getEmf()).findUserByUsername(username));
    }

    AuthServiceImpl(Function<String, Optional<User>> findByUsername) {
        this.findByUsername = findByUsername;
    }

    @Override
    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new AuthException("Enter username and password");
        }
        User user = findByUsername.apply(username.trim())
                .filter(u -> passwordEncoder.matches(password, u.getPassword()))
                .orElseThrow(() -> new AuthException("Invalid username or password"));
        if (!user.isActive() || user.getRoles().isEmpty()) {
            throw new AuthException("Inactive user or no permissions");
        }
        return user;
    }
}
