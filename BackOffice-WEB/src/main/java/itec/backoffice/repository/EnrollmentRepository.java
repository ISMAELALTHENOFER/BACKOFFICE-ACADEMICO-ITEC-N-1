package itec.backoffice.repository;

import itec.backoffice.model.Enrollment;
import itec.backoffice.model.CourseStatus;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    List<Enrollment> findByCommissionId(Long commissionId);

    List<Enrollment> findByStudentCareerStudentId(Long studentId);

    // Duplicate-enrollment check (active statuses) and prerequisite check (PASSED/PROMOTED)
    boolean existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(Long studentId, Long subjectId,
                                                                           Collection<CourseStatus> statuses);
}
