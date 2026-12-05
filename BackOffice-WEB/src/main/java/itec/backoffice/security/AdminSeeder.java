package itec.backoffice.security;

import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Creates the initial ADMIN user from ADMIN_USERNAME / ADMIN_PASSWORD when it does not exist yet. */
@Component
public class AdminSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public AdminSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       @Value("${app.admin.username}") String username,
                       @Value("${app.admin.password}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password.isBlank() || userRepository.findByUsername(username).isPresent()) {
            return;
        }
        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setName("System");
        admin.setLastName("Administrator");
        admin.setDni("00000000");
        admin.setEmail(username + "@itec.local");
        admin.setRoles(Set.of(Role.ADMIN));
        admin.setActive(true);
        userRepository.save(admin);
    }
}
