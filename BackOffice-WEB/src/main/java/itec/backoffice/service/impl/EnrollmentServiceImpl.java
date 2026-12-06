package itec.backoffice.service.impl;

import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.repository.CommissionRepository;
import itec.backoffice.repository.EnrollmentRepository;
import itec.backoffice.repository.StudentCareerRepository;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.EnrollmentService;
import itec.backoffice.service.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class EnrollmentServiceImpl implements EnrollmentService {

    // Ongoing or approved courses block a new enrollment; RETAKE, FAILED and DROPPED allow retaking in another cycle
    private static final Set<CourseStatus> BLOCKING =
            Set.of(CourseStatus.IN_PROGRESS, CourseStatus.REGULAR, CourseStatus.PROMOTED, CourseStatus.PASSED);

    private final EnrollmentRepository enrollmentRepository;
    private final StudentCareerRepository studentCareerRepository;
    private final CommissionRepository commissionRepository;
    private final PrerequisiteValidator prerequisiteValidator;

    public EnrollmentServiceImpl(EnrollmentRepository enrollmentRepository,
                                 StudentCareerRepository studentCareerRepository,
                                 CommissionRepository commissionRepository,
                                 PrerequisiteValidator prerequisiteValidator) {
        this.enrollmentRepository = enrollmentRepository;
        this.studentCareerRepository = studentCareerRepository;
        this.commissionRepository = commissionRepository;
        this.prerequisiteValidator = prerequisiteValidator;
    }

    @Override
    @Transactional
    public Enrollment enroll(Long studentCareerId, Long commissionId) {
        StudentCareer studentCareer = studentCareerRepository.findById(studentCareerId)
                .orElseThrow(() -> new NotFoundException("Student career not found"));
        Commission commission = commissionRepository.findById(commissionId)
                .orElseThrow(() -> new NotFoundException("Commission not found"));
        Subject subject = commission.getSubject();
        Long studentId = studentCareer.getStudent().getId();

        if (studentCareer.getStudent().getStatus() != PersonStatus.ACTIVE) {
            throw new BusinessRuleException("Inactive student cannot be enrolled");
        }
        if (subject.getStatus() != SubjectStatus.ACTIVE) {
            throw new BusinessRuleException("Inactive subject does not accept enrollments");
        }
        if (!subject.getStudyPlan().getId().equals(studentCareer.getStudyPlan().getId())) {
            throw new BusinessRuleException("The subject does not belong to the student's study plan");
        }
        if (enrollmentRepository.existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(
                studentId, subject.getId(), BLOCKING)) {
            throw new ConflictException("The student already has an active or approved enrollment in this subject");
        }
        List<Subject> missing = prerequisiteValidator.missing(studentId, subject.getId());
        if (!missing.isEmpty()) {
            throw new BusinessRuleException("Missing prerequisites: " + missing.stream()
                    .map(s -> s.getCode() + " " + s.getName()).collect(Collectors.joining(", ")));
        }

        Enrollment enrollment = new Enrollment();
        enrollment.setStudentCareer(studentCareer);
        enrollment.setCommission(commission);
        enrollment.setStatus(CourseStatus.IN_PROGRESS);
        enrollment.setEnrolledAt(LocalDateTime.now());
        return enrollmentRepository.save(enrollment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Enrollment> list(Long commissionId, Long studentId) {
        if ((commissionId == null) == (studentId == null)) {
            throw new BusinessRuleException("Filter by commissionId or studentId");
        }
        return commissionId != null
                ? enrollmentRepository.findByCommissionId(commissionId)
                : enrollmentRepository.findByStudentCareerStudentId(studentId);
    }

    @Override
    @Transactional(readOnly = true)
    public Enrollment get(Long id) {
        return enrollmentRepository.findById(id).orElseThrow(() -> new NotFoundException("Enrollment not found"));
    }
}
