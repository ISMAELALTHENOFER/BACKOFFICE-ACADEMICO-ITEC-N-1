package itec.backoffice.dao;

import itec.backoffice.model.User;
import java.util.Optional;
import jakarta.persistence.EntityManagerFactory;

public class UserJpaController extends AbstractJpaController<User> {

    public UserJpaController(EntityManagerFactory emf) {
        super(emf, User.class);
    }

    public Optional<User> findByUsername(String username) {
        return first("SELECT u FROM User u WHERE u.username = ?1", username);
    }

    public boolean existsByUsername(String username) {
        return exists("SELECT COUNT(u) FROM User u WHERE u.username = ?1", username);
    }

    public boolean existsByDni(String dni) {
        return exists("SELECT COUNT(u) FROM User u WHERE u.dni = ?1", dni);
    }

    public boolean existsByEmail(String email) {
        return exists("SELECT COUNT(u) FROM User u WHERE u.email = ?1", email);
    }

    public boolean existsByDniAndIdNot(String dni, Long id) {
        return exists("SELECT COUNT(u) FROM User u WHERE u.dni = ?1 AND u.id <> ?2", dni, id);
    }

    public boolean existsByEmailAndIdNot(String email, Long id) {
        return exists("SELECT COUNT(u) FROM User u WHERE u.email = ?1 AND u.id <> ?2", email, id);
    }
}
