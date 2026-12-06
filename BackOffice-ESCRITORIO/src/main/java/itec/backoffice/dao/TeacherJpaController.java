package itec.backoffice.dao;

import itec.backoffice.model.Teacher;
import java.util.Optional;
import jakarta.persistence.EntityManagerFactory;

public class TeacherJpaController extends AbstractJpaController<Teacher> {

    public TeacherJpaController(EntityManagerFactory emf) {
        super(emf, Teacher.class);
    }

    public Optional<Teacher> findByUserUsername(String username) {
        return first("SELECT t FROM Teacher t WHERE t.user.username = ?1", username);
    }
}
