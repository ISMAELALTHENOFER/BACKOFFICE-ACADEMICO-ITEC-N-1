package itec.backoffice.service.impl;

import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.dao.ExamJpaController;
import itec.backoffice.dao.FinalRecordJpaController;
import itec.backoffice.dao.GradeJpaController;
import itec.backoffice.dao.SubjectJpaController;
import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Exam;
import itec.backoffice.model.FinalRecord;
import itec.backoffice.model.Grade;
import itec.backoffice.model.RecordStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Subject;
import itec.backoffice.model.User;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.security.Session;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.FinalRecordService;
import itec.backoffice.service.NotFoundException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class FinalRecordServiceImpl implements FinalRecordService {

    private final FinalRecordJpaController finalRecordDao;
    private final ExamJpaController examDao;
    private final CommissionJpaController commissionDao;
    private final EnrollmentJpaController enrollmentDao;
    private final GradeJpaController gradeDao;
    private final PrerequisiteValidator prerequisiteValidator;
    private final CourseStatusCalculator calculator;
    private final AuditService auditService;

    public FinalRecordServiceImpl() {
        this(new FinalRecordJpaController(Conexion.getEmf()), new ExamJpaController(Conexion.getEmf()),
                new CommissionJpaController(Conexion.getEmf()), new EnrollmentJpaController(Conexion.getEmf()),
                new GradeJpaController(Conexion.getEmf()),
                new PrerequisiteValidator(new EnrollmentJpaController(Conexion.getEmf()),
                        new SubjectJpaController(Conexion.getEmf())),
                new CourseStatusCalculator(), new AuditServiceImpl());
    }

    FinalRecordServiceImpl(FinalRecordJpaController finalRecordDao, ExamJpaController examDao,
                           CommissionJpaController commissionDao, EnrollmentJpaController enrollmentDao,
                           GradeJpaController gradeDao, PrerequisiteValidator prerequisiteValidator,
                           CourseStatusCalculator calculator, AuditService auditService) {
        this.finalRecordDao = finalRecordDao;
        this.examDao = examDao;
        this.commissionDao = commissionDao;
        this.enrollmentDao = enrollmentDao;
        this.gradeDao = gradeDao;
        this.prerequisiteValidator = prerequisiteValidator;
        this.calculator = calculator;
        this.auditService = auditService;
    }

    @Override
    public FinalRecord create(Long commissionId, LocalDate date, String description) {
        Session.requireRole(Role.TEACHER);
        Commission commission = commissionDao.findById(commissionId)
                .orElseThrow(() -> new NotFoundException("Commission not found"));
        Session.requireCommissionTeacher(commission);
        if (date == null) {
            throw new BusinessRuleException("The exam date is required");
        }
        Exam exam = new Exam();
        exam.setCommission(commission);
        exam.setType(AssessmentType.FINAL);
        exam.setDate(date);
        exam.setDescription(description);
        FinalRecord record = new FinalRecord();
        // shortcut: exam and record commit in two transactions; a failure in between leaves a FINAL exam without record
        record.setExam(examDao.save(exam));
        record.setStatus(RecordStatus.OPEN);
        return finalRecordDao.save(record);
    }

    @Override
    public List<FinalRecord> list(Long commissionId) {
        Session.requireRole(Role.TEACHER, Role.ADMIN, Role.STAFF);
        return finalRecordDao.findByExamCommissionId(commissionId);
    }

    @Override
    public Grade registerFinalGrade(Long finalRecordId, Long enrollmentId, BigDecimal value) {
        Session.requireRole(Role.TEACHER);
        FinalRecord record = find(finalRecordId);
        requireOpen(record);
        BigDecimal grade = GradeServiceImpl.checkGrade(value);
        Commission commission = record.getExam().getCommission();
        Session.requireCommissionTeacher(commission);
        Enrollment enrollment = enrollmentDao.findById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Enrollment not found"));
        if (!enrollment.getCommission().getId().equals(commission.getId())) {
            throw new BusinessRuleException("The student is not enrolled in this commission");
        }
        if (enrollment.getStatus() != CourseStatus.REGULAR) {
            throw new BusinessRuleException("Only students with REGULAR status can take the final exam");
        }
        List<Subject> missing = missingPrerequisites(enrollment);
        if (!missing.isEmpty()) {
            throw new BusinessRuleException("Missing approved prerequisites: "
                    + missing.stream().map(Subject::getName).collect(Collectors.joining(", ")));
        }
        if (gradeDao.findByEnrollmentIdAndExamId(enrollmentId, record.getExam().getId()).isPresent()) {
            throw new ConflictException("The student already has a grade for this exam");
        }
        Grade saved = new Grade();
        saved.setEnrollment(enrollment);
        saved.setExam(record.getExam());
        saved.setValue(grade);
        saved.setDate(LocalDateTime.now());
        return gradeDao.save(saved);
    }

    @Override
    public FinalRecord close(Long finalRecordId) {
        Session.requireRole(Role.TEACHER);
        FinalRecord record = find(finalRecordId);
        Commission commission = record.getExam().getCommission();
        Session.requireCommissionTeacher(commission);
        requireOpen(record);
        Map<Long, Grade> grades = gradeDao.findByExamId(record.getExam().getId()).stream()
                .collect(Collectors.toMap(g -> g.getEnrollment().getId(), g -> g));
        // Required grades (RN-24): REGULAR students with every prerequisite approved
        List<String> pending = enrollmentDao.findByCommissionId(commission.getId()).stream()
                .filter(e -> e.getStatus() == CourseStatus.REGULAR && !grades.containsKey(e.getId()))
                .filter(e -> missingPrerequisites(e).isEmpty())
                .map(e -> {
                    User u = e.getStudentCareer().getStudent().getUser();
                    return u.getLastName() + " " + u.getName();
                })
                .toList();
        if (!pending.isEmpty()) {
            throw new BusinessRuleException("Students without final grade: " + String.join(", ", pending));
        }
        List<Enrollment> results = grades.values().stream().map(grade -> {
            Enrollment enrollment = grade.getEnrollment();
            enrollment.setFinalGrade(grade.getValue());
            enrollment.setStatus(calculator.finalResult(grade.getValue()));
            return enrollment;
        }).toList();
        // shortcut: results and record status commit in two transactions; if the second fails, closing again repairs it
        enrollmentDao.saveAll(results);
        record.setStatus(RecordStatus.CLOSED);
        record.setClosedAt(LocalDateTime.now());
        record.setClosedBy(Session.get());
        FinalRecord saved = finalRecordDao.save(record);
        auditService.record("FINAL_RECORD_CLOSE", "final_record", finalRecordId, "OPEN", "CLOSED", null);
        return saved;
    }

    @Override
    public FinalRecord reopen(Long finalRecordId, String reason) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("A reason is required to reopen a final record");
        }
        FinalRecord record = find(finalRecordId);
        if (record.getStatus() != RecordStatus.CLOSED) {
            throw new ConflictException("The final record is not closed");
        }
        List<Enrollment> reverted = gradeDao.findByExamId(record.getExam().getId()).stream().map(grade -> {
            Enrollment enrollment = grade.getEnrollment();
            enrollment.setStatus(CourseStatus.REGULAR);
            enrollment.setFinalGrade(null);
            return enrollment;
        }).toList();
        enrollmentDao.saveAll(reverted);
        record.setStatus(RecordStatus.OPEN);
        record.setClosedAt(null);
        record.setClosedBy(null);
        FinalRecord saved = finalRecordDao.save(record);
        auditService.record("FINAL_RECORD_REOPEN", "final_record", finalRecordId, "CLOSED", "OPEN", reason);
        return saved;
    }

    private FinalRecord find(Long id) {
        return finalRecordDao.findById(id).orElseThrow(() -> new NotFoundException("Final record not found"));
    }

    private static void requireOpen(FinalRecord record) {
        if (record.getStatus() == RecordStatus.CLOSED) {
            throw new ConflictException("The final record is closed");
        }
    }

    private List<Subject> missingPrerequisites(Enrollment enrollment) {
        return prerequisiteValidator.missing(enrollment.getStudentCareer().getStudent().getId(),
                enrollment.getCommission().getSubject().getId());
    }
}
