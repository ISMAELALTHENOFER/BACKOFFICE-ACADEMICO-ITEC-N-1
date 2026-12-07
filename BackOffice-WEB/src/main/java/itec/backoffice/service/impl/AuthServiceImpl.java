package itec.backoffice.service.impl;

import itec.backoffice.model.User;
import itec.backoffice.repository.UserRepository;
import itec.backoffice.security.Session;
import itec.backoffice.service.AuthService;
import itec.backoffice.service.InvalidCredentialsException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Session session;

    public AuthServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder, Session session) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.session = session;
    }

    @Override
    public String login(String username, String password) {
        if (username == null || password == null) {
            throw new InvalidCredentialsException();
        }
        User user = userRepository.findByUsername(username)
                .filter(u -> passwordEncoder.matches(password, u.getPassword()))
                .orElseThrow(InvalidCredentialsException::new);
        if (!user.isActive() || user.getRoles().isEmpty()) {
            throw new AccessDeniedException("Usuario inactivo o sin permisos");
        }
        return session.start(user);
    }
}
