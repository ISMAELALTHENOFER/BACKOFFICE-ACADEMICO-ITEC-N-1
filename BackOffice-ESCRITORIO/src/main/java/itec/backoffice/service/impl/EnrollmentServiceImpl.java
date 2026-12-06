package itec.backoffice.service.impl;

import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.dao.StudentCareerJpaController;
import itec.backoffice.dao.SubjectJpaController;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.security.Session;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.EnrollmentService;
import itec.backoffice.service.NotFoundException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class EnrollmentServiceImpl implements EnrollmentService {

    // Ongoing or approved courses block a new enrollment; RETAKE, FAILED and DROPPED allow retaking in another cycle
    private static final Set<CourseStatus> BLOCKING =
            Set.of(CourseStatus.IN_PROGRESS, CourseStatus.REGULAR, CourseStatus.PROMOTED, CourseStatus.PASSED);

    private final EnrollmentJpaController enrollmentDao;
    private final StudentCareerJpaController studentCareerDao;
    private final CommissionJpaController commissionDao;
    private final PrerequisiteValidator prerequisiteValidator;

    public EnrollmentServiceImpl() {
        this(new EnrollmentJpaController(Conexion.getEmf()), new StudentCareerJpaController(Conexion.getEmf()),
                new CommissionJpaController(Conexion.getEmf()),
                new PrerequisiteValidator(new EnrollmentJpaController(Conexion.getEmf()),
                        new SubjectJpaController(Conexion.getEmf())));
    }

    EnrollmentServiceImpl(EnrollmentJpaController enrollmentDao, StudentCareerJpaController studentCareerDao,
                          CommissionJpaController commissionDao, PrerequisiteValidator prerequisiteValidator) {
        this.enrollmentDao = enrollmentDao;
        this.studentCareerDao = studentCareerDao;
        this.commissionDao = commissionDao;
        this.prerequisiteValidator = prerequisiteValidator;
    }

    @Override
    public Enrollment enroll(Long studentCareerId, Long commissionId) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        StudentCareer studentCareer = studentCareerDao.findById(studentCareerId)
                .orElseThrow(() -> new NotFoundException("Student career not found"));
        Commission commission = commissionDao.findById(commissionId)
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
        if (enrollmentDao.existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(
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
        return enrollmentDao.save(enrollment);
    }

    @Override
    public List<Enrollment> list(Long commissionId, Long studentId) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        if ((commissionId == null) == (studentId == null)) {
            throw new BusinessRuleException("Filter by commissionId or studentId");
        }
        return commissionId != null
                ? enrollmentDao.findByCommissionId(commissionId)
                : enrollmentDao.findByStudentCareerStudentId(studentId);
    }

    @Override
    public Enrollment get(Long id) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return enrollmentDao.findById(id).orElseThrow(() -> new NotFoundException("Enrollment not found"));
    }

    @Override
    public List<StudentCareer> studentCareers() {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return studentCareerDao.findAll();
    }

    @Override
    public List<Commission> commissions() {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return commissionDao.findAll();
    }
}
