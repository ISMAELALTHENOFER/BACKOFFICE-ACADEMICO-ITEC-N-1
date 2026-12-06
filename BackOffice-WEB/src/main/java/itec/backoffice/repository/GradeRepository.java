package itec.backoffice.repository;

import itec.backoffice.model.Grade;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GradeRepository extends JpaRepository<Grade, Long> {

    List<Grade> findByEnrollmentId(Long enrollmentId);

    Optional<Grade> findByEnrollmentIdAndExamId(Long enrollmentId, Long examId);

    List<Grade> findByExamId(Long examId);
}
