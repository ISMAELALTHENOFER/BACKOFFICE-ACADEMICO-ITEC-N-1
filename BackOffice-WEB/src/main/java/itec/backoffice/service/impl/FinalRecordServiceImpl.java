package itec.backoffice.service.impl;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Exam;
import itec.backoffice.model.FinalRecord;
import itec.backoffice.model.Grade;
import itec.backoffice.model.RecordStatus;
import itec.backoffice.model.Subject;
import itec.backoffice.model.User;
import itec.backoffice.repository.CommissionRepository;
import itec.backoffice.repository.EnrollmentRepository;
import itec.backoffice.repository.ExamRepository;
import itec.backoffice.repository.FinalRecordRepository;
import itec.backoffice.repository.GradeRepository;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.security.Authorizer;
import itec.backoffice.security.CurrentUser;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.FinalRecordService;
import itec.backoffice.service.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class FinalRecordServiceImpl implements FinalRecordService {

    private final FinalRecordRepository finalRecordRepository;
    private final ExamRepository examRepository;
    private final CommissionRepository commissionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final GradeRepository gradeRepository;
    private final PrerequisiteValidator prerequisiteValidator;
    private final CourseStatusCalculator calculator;
    private final Authorizer authorizer;
    private final CurrentUser currentUser;
    private final AuditService auditService;

    public FinalRecordServiceImpl(FinalRecordRepository finalRecordRepository, ExamRepository examRepository,
                                  CommissionRepository commissionRepository, EnrollmentRepository enrollmentRepository,
                                  GradeRepository gradeRepository, PrerequisiteValidator prerequisiteValidator,
                                  CourseStatusCalculator calculator, Authorizer authorizer, CurrentUser currentUser,
                                  AuditService auditService) {
        this.finalRecordRepository = finalRecordRepository;
        this.examRepository = examRepository;
        this.commissionRepository = commissionRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradeRepository = gradeRepository;
        this.prerequisiteValidator = prerequisiteValidator;
        this.calculator = calculator;
        this.authorizer = authorizer;
        this.currentUser = currentUser;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public FinalRecord create(Long commissionId, LocalDate date, String description) {
        Commission commission = commissionRepository.findById(commissionId)
                .orElseThrow(() -> new NotFoundException("Comisión no encontrada"));
        authorizer.requireCommissionTeacher(commission);
        if (date == null) {
            throw new BusinessRuleException("La fecha de la evaluación es obligatoria");
        }
        Exam exam = new Exam();
        exam.setCommission(commission);
        exam.setType(AssessmentType.FINAL);
        exam.setDate(date);
        exam.setDescription(description);
        FinalRecord record = new FinalRecord();
        record.setExam(examRepository.save(exam));
        record.setStatus(RecordStatus.OPEN);
        return finalRecordRepository.save(record);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinalRecord> list(Long commissionId) {
        return finalRecordRepository.findByExamCommissionId(commissionId);
    }

    @Override
    @Transactional
    public Grade registerFinalGrade(Long finalRecordId, Long enrollmentId, BigDecimal value) {
        FinalRecord record = find(finalRecordId);
        requireOpen(record);
        BigDecimal grade = GradeServiceImpl.checkGrade(value);
        Commission commission = record.getExam().getCommission();
        authorizer.requireCommissionTeacher(commission);
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Inscripción no encontrada"));
        if (!enrollment.getCommission().getId().equals(commission.getId())) {
            throw new BusinessRuleException("El alumno no está inscripto en esta comisión");
        }
        if (enrollment.getStatus() != CourseStatus.REGULAR) {
            throw new BusinessRuleException("Solo los alumnos en condición REGULAR pueden rendir el examen final");
        }
        List<Subject> missing = missingPrerequisites(enrollment);
        if (!missing.isEmpty()) {
            throw new BusinessRuleException("Correlativas aprobadas faltantes: "
                    + missing.stream().map(Subject::getName).collect(Collectors.joining(", ")));
        }
        if (gradeRepository.findByEnrollmentIdAndExamId(enrollmentId, record.getExam().getId()).isPresent()) {
            throw new ConflictException("El alumno ya tiene una nota para esta evaluación");
        }
        Grade saved = new Grade();
        saved.setEnrollment(enrollment);
        saved.setExam(record.getExam());
        saved.setValue(grade);
        saved.setDate(LocalDateTime.now());
        return gradeRepository.save(saved);
    }

    @Override
    @Transactional
    public FinalRecord close(Long finalRecordId) {
        FinalRecord record = find(finalRecordId);
        Commission commission = record.getExam().getCommission();
        authorizer.requireCommissionTeacher(commission);
        requireOpen(record);
        Map<Long, Grade> grades = gradeRepository.findByExamId(record.getExam().getId()).stream()
                .collect(Collectors.toMap(g -> g.getEnrollment().getId(), g -> g));
        // Required grades (RN-24): REGULAR students with every prerequisite approved
        List<String> pending = enrollmentRepository.findByCommissionId(commission.getId()).stream()
                .filter(e -> e.getStatus() == CourseStatus.REGULAR && !grades.containsKey(e.getId()))
                .filter(e -> missingPrerequisites(e).isEmpty())
                .map(e -> {
                    User u = e.getStudentCareer().getStudent().getUser();
                    return u.getLastName() + " " + u.getName();
                })
                .toList();
        if (!pending.isEmpty()) {
            throw new BusinessRuleException("Alumnos sin nota final: " + String.join(", ", pending));
        }
        for (Grade grade : grades.values()) {
            Enrollment enrollment = grade.getEnrollment();
            enrollment.setFinalGrade(grade.getValue());
            enrollment.setStatus(calculator.finalResult(grade.getValue()));
            enrollmentRepository.save(enrollment);
        }
        record.setStatus(RecordStatus.CLOSED);
        record.setClosedAt(LocalDateTime.now());
        record.setClosedBy(currentUser.get());
        auditService.record("FINAL_RECORD_CLOSE", "final_record", finalRecordId, "OPEN", "CLOSED", null);
        return finalRecordRepository.save(record);
    }

    @Override
    @Transactional
    public FinalRecord reopen(Long finalRecordId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Debe indicar un motivo para reabrir el acta de final");
        }
        FinalRecord record = find(finalRecordId);
        if (record.getStatus() != RecordStatus.CLOSED) {
            throw new ConflictException("El acta de final no está cerrada");
        }
        for (Grade grade : gradeRepository.findByExamId(record.getExam().getId())) {
            Enrollment enrollment = grade.getEnrollment();
            enrollment.setStatus(CourseStatus.REGULAR);
            enrollment.setFinalGrade(null);
            enrollmentRepository.save(enrollment);
        }
        record.setStatus(RecordStatus.OPEN);
        record.setClosedAt(null);
        record.setClosedBy(null);
        auditService.record("FINAL_RECORD_REOPEN", "final_record", finalRecordId, "CLOSED", "OPEN", reason);
        return finalRecordRepository.save(record);
    }

    private FinalRecord find(Long id) {
        return finalRecordRepository.findById(id).orElseThrow(() -> new NotFoundException("Acta de final no encontrada"));
    }

    private static void requireOpen(FinalRecord record) {
        if (record.getStatus() == RecordStatus.CLOSED) {
            throw new ConflictException("El acta de final está cerrada");
        }
    }

    private List<Subject> missingPrerequisites(Enrollment enrollment) {
        return prerequisiteValidator.missing(enrollment.getStudentCareer().getStudent().getId(),
                enrollment.getCommission().getSubject().getId());
    }
}
