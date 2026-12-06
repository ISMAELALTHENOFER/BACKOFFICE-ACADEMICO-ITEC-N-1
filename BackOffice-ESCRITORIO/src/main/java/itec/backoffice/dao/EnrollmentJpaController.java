package itec.backoffice.dao;

import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import java.util.Collection;
import java.util.List;
import jakarta.persistence.EntityManagerFactory;

public class EnrollmentJpaController extends AbstractJpaController<Enrollment> {

    public EnrollmentJpaController(EntityManagerFactory emf) {
        super(emf, Enrollment.class);
    }

    public List<Enrollment> findByCommissionId(Long commissionId) {
        return list("SELECT e FROM Enrollment e WHERE e.commission.id = ?1 ORDER BY e.id", commissionId);
    }

    public List<Enrollment> findByStudentCareerStudentId(Long studentId) {
        return list("SELECT e FROM Enrollment e WHERE e.studentCareer.student.id = ?1 ORDER BY e.id", studentId);
    }

    // Duplicate-enrollment check (active statuses) and prerequisite check (PASSED/PROMOTED)
    public boolean existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(Long studentId, Long subjectId,
                                                                                  Collection<CourseStatus> statuses) {
        return exists("""
                SELECT COUNT(e) FROM Enrollment e
                WHERE e.studentCareer.student.id = ?1 AND e.commission.subject.id = ?2 AND e.status IN ?3""",
                studentId, subjectId, statuses);
    }
}
