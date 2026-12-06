package itec.backoffice.dao;

import itec.backoffice.model.Student;
import java.util.Optional;
import jakarta.persistence.EntityManagerFactory;

public class StudentJpaController extends AbstractJpaController<Student> {

    public StudentJpaController(EntityManagerFactory emf) {
        super(emf, Student.class);
    }

    public Optional<Student> findByUserDni(String dni) {
        return first("SELECT s FROM Student s WHERE s.user.dni = ?1", dni);
    }

    public Optional<Student> findByUserUsername(String username) {
        return first("SELECT s FROM Student s WHERE s.user.username = ?1", username);
    }
}
