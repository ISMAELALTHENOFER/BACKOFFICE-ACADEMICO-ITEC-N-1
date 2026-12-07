package itec.backoffice.rule;

import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Subject;
import itec.backoffice.repository.EnrollmentRepository;
import itec.backoffice.repository.SubjectRepository;
import itec.backoffice.service.NotFoundException;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Prerequisite rules shared by subjects (cycles), enrollments and finals (missing approvals). */
@Component
public class PrerequisiteValidator {

    private static final Set<CourseStatus> APPROVED = Set.of(CourseStatus.PASSED, CourseStatus.PROMOTED);

    private final EnrollmentRepository enrollmentRepository;
    private final SubjectRepository subjectRepository;

    public PrerequisiteValidator(EnrollmentRepository enrollmentRepository, SubjectRepository subjectRepository) {
        this.enrollmentRepository = enrollmentRepository;
        this.subjectRepository = subjectRepository;
    }

    /** Prerequisites of the subject the student has not passed or promoted yet. */
    public List<Subject> missing(Long studentId, Long subjectId) {
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new NotFoundException("Materia no encontrada"));
        return subject.getPrerequisites().stream()
                .filter(p -> !enrollmentRepository
                        .existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(studentId, p.getId(), APPROVED))
                .toList();
    }

    /** True when adding prerequisite to subject is a self-reference or closes a cycle of any length. */
    public boolean createsCycle(Subject subject, Subject prerequisite) {
        Deque<Subject> pending = new ArrayDeque<>(List.of(prerequisite));
        Set<Long> visited = new HashSet<>();
        while (!pending.isEmpty()) {
            Subject current = pending.pop();
            if (current.getId().equals(subject.getId())) {
                return true;
            }
            if (visited.add(current.getId())) {
                pending.addAll(current.getPrerequisites());
            }
        }
        return false;
    }
}
