package itec.backoffice.dao;

import itec.backoffice.model.Grade;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManagerFactory;

public class GradeJpaController extends AbstractJpaController<Grade> {

    public GradeJpaController(EntityManagerFactory emf) {
        super(emf, Grade.class);
    }

    public List<Grade> findByEnrollmentId(Long enrollmentId) {
        return list("SELECT g FROM Grade g WHERE g.enrollment.id = ?1 ORDER BY g.id", enrollmentId);
    }

    public Optional<Grade> findByEnrollmentIdAndExamId(Long enrollmentId, Long examId) {
        return first("SELECT g FROM Grade g WHERE g.enrollment.id = ?1 AND g.exam.id = ?2", enrollmentId, examId);
    }

    public List<Grade> findByExamId(Long examId) {
        return list("SELECT g FROM Grade g WHERE g.exam.id = ?1 ORDER BY g.id", examId);
    }
}
