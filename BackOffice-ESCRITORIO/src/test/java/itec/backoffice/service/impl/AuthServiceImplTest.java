package itec.backoffice.service.impl;

import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.service.AuthException;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthServiceImplTest {

    private static final String PASSWORD = "secret123";

    private final Map<String, User> users = new HashMap<>();
    private final AuthServiceImpl authService = new AuthServiceImpl(name -> Optional.ofNullable(users.get(name)));

    private User add(String username, boolean active, Set<Role> roles) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(new BCryptPasswordEncoder().encode(PASSWORD));
        u.setActive(active);
        u.setRoles(roles);
        users.put(username, u);
        return u;
    }

    private void assertFails(String message, String username, String password) {
        assertEquals(message, assertThrows(AuthException.class, () -> authService.login(username, password)).getMessage());
    }

    @Test
    void validUserLogsIn() {
        User admin = add("admin", true, Set.of(Role.ADMIN));
        assertSame(admin, authService.login("admin", PASSWORD));
    }

    @Test
    void wrongPasswordFails() {
        add("admin", true, Set.of(Role.ADMIN));
        assertFails("Invalid username or password", "admin", "wrong");
    }

    @Test
    void unknownUserFails() {
        assertFails("Invalid username or password", "ghost", PASSWORD);
    }

    @Test
    void inactiveUserFails() {
        add("old", false, Set.of(Role.ADMIN));
        assertFails("Inactive user or no permissions", "old", PASSWORD);
    }

    @Test
    void userWithoutRolesFails() {
        add("norole", true, Set.of());
        assertFails("Inactive user or no permissions", "norole", PASSWORD);
    }

    @Test
    void blankInputFails() {
        assertFails("Enter username and password", "  ", PASSWORD);
        assertFails("Enter username and password", "admin", "");
    }

    @Test
    void usernameIsTrimmed() {
        User admin = add("admin", true, Set.of(Role.ADMIN));
        assertSame(admin, authService.login("  admin  ", PASSWORD));
    }
}
