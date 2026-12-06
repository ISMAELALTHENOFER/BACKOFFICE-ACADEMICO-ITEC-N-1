package itec.backoffice.repository;

import itec.backoffice.model.Student;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByUserDni(String dni);

    Optional<Student> findByUserUsername(String username);
}
