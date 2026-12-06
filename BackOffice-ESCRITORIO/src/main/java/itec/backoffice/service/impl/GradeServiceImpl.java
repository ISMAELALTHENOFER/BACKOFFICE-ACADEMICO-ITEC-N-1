package itec.backoffice.service.impl;

import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.dao.ExamJpaController;
import itec.backoffice.dao.FinalRecordJpaController;
import itec.backoffice.dao.GradeJpaController;
import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Exam;
import itec.backoffice.model.FinalRecord;
import itec.backoffice.model.Grade;
import itec.backoffice.model.RecordStatus;
import itec.backoffice.model.Role;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.security.Session;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.GradeService;
import itec.backoffice.service.NotFoundException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class GradeServiceImpl implements GradeService {

    private final ExamJpaController examDao;
    private final GradeJpaController gradeDao;
    private final CommissionJpaController commissionDao;
    private final EnrollmentJpaController enrollmentDao;
    private final FinalRecordJpaController finalRecordDao;
    private final CourseStatusCalculator calculator;
    private final AuditService auditService;

    public GradeServiceImpl() {
        this(new ExamJpaController(Conexion.getEmf()), new GradeJpaController(Conexion.getEmf()),
                new CommissionJpaController(Conexion.getEmf()), new EnrollmentJpaController(Conexion.getEmf()),
                new FinalRecordJpaController(Conexion.getEmf()), new CourseStatusCalculator(), new AuditServiceImpl());
    }

    GradeServiceImpl(ExamJpaController examDao, GradeJpaController gradeDao, CommissionJpaController commissionDao,
                     EnrollmentJpaController enrollmentDao, FinalRecordJpaController finalRecordDao,
                     CourseStatusCalculator calculator, AuditService auditService) {
        this.examDao = examDao;
        this.gradeDao = gradeDao;
        this.commissionDao = commissionDao;
        this.enrollmentDao = enrollmentDao;
        this.finalRecordDao = finalRecordDao;
        this.calculator = calculator;
        this.auditService = auditService;
    }

    /** RN-19: 0..10 with at most one decimal. */
    static BigDecimal checkGrade(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.TEN) > 0
                || value.stripTrailingZeros().scale() > 1) {
            throw new BusinessRuleException("The grade must be between 0 and 10 with at most one decimal");
        }
        return value.setScale(1, RoundingMode.HALF_UP);
    }

    static void requireOpenAttendance(Commission commission) {
        if (commission.isAttendanceClosed()) {
            throw new ConflictException("The attendance of the commission is closed");
        }
    }

    @Override
    public List<Commission> commissions() {
        Session.requireRole(Role.TEACHER, Role.ADMIN, Role.STAFF);
        boolean staff = Session.hasRole(Role.ADMIN) || Session.hasRole(Role.STAFF);
        return commissionDao.search(null, null, staff ? null : Session.get().getId());
    }

    @Override
    public List<Enrollment> enrollments(Long commissionId) {
        Session.requireRole(Role.TEACHER, Role.ADMIN, Role.STAFF);
        return enrollmentDao.findByCommissionId(commissionId);
    }

    @Override
    public Exam createExam(Long commissionId, AssessmentType type, LocalDate date, String description,
                           Long makeupOfId) {
        Session.requireRole(Role.TEACHER);
        Commission commission = commissionDao.findById(commissionId)
                .orElseThrow(() -> new NotFoundException("Commission not found"));
        Session.requireCommissionTeacher(commission);
        requireOpenAttendance(commission);
        if (type == null || type == AssessmentType.FINAL) {
            throw new BusinessRuleException("The exam type must be PRACTICAL_ASSIGNMENT, MIDTERM or MAKEUP");
        }
        if (date == null) {
            throw new BusinessRuleException("The exam date is required");
        }
        Exam makeupOf = null;
        if (type == AssessmentType.MIDTERM && examDao.countByCommissionIdAndType(commissionId, type) >= 2) {
            throw new BusinessRuleException("A commission has at most two midterms");
        }
        if (type == AssessmentType.MAKEUP) {
            makeupOf = makeupOfId == null ? null : examDao.findById(makeupOfId).orElse(null);
            if (makeupOf == null || makeupOf.getType() != AssessmentType.MIDTERM
                    || !makeupOf.getCommission().getId().equals(commissionId)) {
                throw new BusinessRuleException("A makeup must refer to a midterm of the same commission");
            }
            if (examDao.existsByMakeupOfId(makeupOfId)) {
                throw new ConflictException("The midterm already has a makeup");
            }
        }
        Exam exam = new Exam();
        exam.setCommission(commission);
        exam.setType(type);
        exam.setDate(date);
        exam.setDescription(description);
        exam.setMakeupOf(makeupOf);
        return examDao.save(exam);
    }

    @Override
    public List<Exam> listExams(Long commissionId) {
        Session.requireRole(Role.TEACHER, Role.ADMIN, Role.STAFF);
        return examDao.findByCommissionId(commissionId);
    }

    @Override
    public Grade registerGrade(Long examId, Long enrollmentId, BigDecimal value) {
        Session.requireRole(Role.TEACHER);
        BigDecimal grade = checkGrade(value);
        Exam exam = examDao.findById(examId).orElseThrow(() -> new NotFoundException("Exam not found"));
        if (exam.getType() == AssessmentType.FINAL) {
            throw new BusinessRuleException("Final grades are registered through the final record");
        }
        Commission commission = exam.getCommission();
        Session.requireCommissionTeacher(commission);
        Enrollment enrollment = enrollmentDao.findById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Enrollment not found"));
        if (!enrollment.getCommission().getId().equals(commission.getId())
                || enrollment.getStatus() != CourseStatus.IN_PROGRESS) {
            throw new BusinessRuleException("The student is not enrolled in progress in this commission");
        }
        requireOpenAttendance(commission);
        if (gradeDao.findByEnrollmentIdAndExamId(enrollmentId, examId).isPresent()) {
            throw new ConflictException("The student already has a grade for this exam");
        }
        if (exam.getType() == AssessmentType.MAKEUP) {
            boolean failedMidterm = gradeDao
                    .findByEnrollmentIdAndExamId(enrollmentId, exam.getMakeupOf().getId())
                    .filter(g -> g.getValue().compareTo(new BigDecimal("6")) < 0)
                    .isPresent();
            if (!failedMidterm) {
                throw new BusinessRuleException("A makeup is only allowed for a failed midterm");
            }
        }
        Grade saved = new Grade();
        saved.setEnrollment(enrollment);
        saved.setExam(exam);
        saved.setValue(grade);
        saved.setDate(LocalDateTime.now());
        saved = gradeDao.save(saved);
        updateAverage(enrollment);
        return saved;
    }

    @Override
    public List<Grade> listGrades(Long examId) {
        Session.requireRole(Role.TEACHER, Role.ADMIN, Role.STAFF);
        return gradeDao.findByExamId(examId);
    }

    @Override
    public Grade modifyGrade(Long gradeId, BigDecimal value) {
        Session.requireRole(Role.TEACHER);
        BigDecimal newValue = checkGrade(value);
        Grade grade = gradeDao.findById(gradeId).orElseThrow(() -> new NotFoundException("Grade not found"));
        Exam exam = grade.getExam();
        Session.requireCommissionTeacher(exam.getCommission());
        boolean isFinal = exam.getType() == AssessmentType.FINAL;
        if (isFinal) {
            FinalRecord record = finalRecordDao.findByExamId(exam.getId())
                    .orElseThrow(() -> new NotFoundException("Final record not found"));
            if (record.getStatus() == RecordStatus.CLOSED) {
                throw new ConflictException("The final record is closed");
            }
        } else {
            requireOpenAttendance(exam.getCommission());
        }
        String oldValue = grade.getValue().toPlainString();
        grade.setValue(newValue);
        grade.setDate(LocalDateTime.now());
        gradeDao.save(grade);
        auditService.record("GRADE_UPDATE", "grade", gradeId, oldValue, newValue.toPlainString(), null);
        if (!isFinal) {
            updateAverage(grade.getEnrollment());
        }
        return grade;
    }

    // Status is fixed when attendance closes (RN-18/21); here only the running average is kept
    private void updateAverage(Enrollment enrollment) {
        enrollment.setAverage(calculator.average(gradeDao.findByEnrollmentId(enrollment.getId())));
        enrollmentDao.save(enrollment);
    }
}
