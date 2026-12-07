package itec.backoffice.service.impl;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Exam;
import itec.backoffice.model.FinalRecord;
import itec.backoffice.model.Grade;
import itec.backoffice.model.RecordStatus;
import itec.backoffice.repository.CommissionRepository;
import itec.backoffice.repository.EnrollmentRepository;
import itec.backoffice.repository.ExamRepository;
import itec.backoffice.repository.FinalRecordRepository;
import itec.backoffice.repository.GradeRepository;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.security.Authorizer;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.GradeService;
import itec.backoffice.service.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class GradeServiceImpl implements GradeService {

    private final ExamRepository examRepository;
    private final GradeRepository gradeRepository;
    private final CommissionRepository commissionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final FinalRecordRepository finalRecordRepository;
    private final CourseStatusCalculator calculator;
    private final Authorizer authorizer;
    private final AuditService auditService;

    public GradeServiceImpl(ExamRepository examRepository, GradeRepository gradeRepository,
                            CommissionRepository commissionRepository, EnrollmentRepository enrollmentRepository,
                            FinalRecordRepository finalRecordRepository, CourseStatusCalculator calculator,
                            Authorizer authorizer, AuditService auditService) {
        this.examRepository = examRepository;
        this.gradeRepository = gradeRepository;
        this.commissionRepository = commissionRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.finalRecordRepository = finalRecordRepository;
        this.calculator = calculator;
        this.authorizer = authorizer;
        this.auditService = auditService;
    }

    /** RN-19: 0..10 with at most one decimal. */
    static BigDecimal checkGrade(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.TEN) > 0
                || value.stripTrailingZeros().scale() > 1) {
            throw new BusinessRuleException("La nota debe estar entre 0 y 10, con un decimal como máximo");
        }
        return value.setScale(1, RoundingMode.HALF_UP);
    }

    static void requireOpenAttendance(Commission commission) {
        if (commission.isAttendanceClosed()) {
            throw new ConflictException("La asistencia de la comisión está cerrada");
        }
    }

    @Override
    @Transactional
    public Exam createExam(Long commissionId, AssessmentType type, LocalDate date, String description,
                           Long makeupOfId) {
        Commission commission = commissionRepository.findById(commissionId)
                .orElseThrow(() -> new NotFoundException("Comisión no encontrada"));
        authorizer.requireCommissionTeacher(commission);
        requireOpenAttendance(commission);
        if (type == null || type == AssessmentType.FINAL) {
            throw new BusinessRuleException("El tipo de evaluación debe ser PRACTICAL_ASSIGNMENT, MIDTERM o MAKEUP");
        }
        if (date == null) {
            throw new BusinessRuleException("La fecha de la evaluación es obligatoria");
        }
        Exam makeupOf = null;
        if (type == AssessmentType.MIDTERM && examRepository.countByCommissionIdAndType(commissionId, type) >= 2) {
            throw new BusinessRuleException("Una comisión puede tener como máximo dos parciales");
        }
        if (type == AssessmentType.MAKEUP) {
            makeupOf = makeupOfId == null ? null : examRepository.findById(makeupOfId).orElse(null);
            if (makeupOf == null || makeupOf.getType() != AssessmentType.MIDTERM
                    || !makeupOf.getCommission().getId().equals(commissionId)) {
                throw new BusinessRuleException("El recuperatorio debe corresponder a un parcial de la misma comisión");
            }
            if (examRepository.existsByMakeupOfId(makeupOfId)) {
                throw new ConflictException("El parcial ya tiene un recuperatorio");
            }
        }
        Exam exam = new Exam();
        exam.setCommission(commission);
        exam.setType(type);
        exam.setDate(date);
        exam.setDescription(description);
        exam.setMakeupOf(makeupOf);
        return examRepository.save(exam);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Exam> listExams(Long commissionId) {
        return examRepository.findByCommissionId(commissionId);
    }

    @Override
    @Transactional
    public Grade registerGrade(Long examId, Long enrollmentId, BigDecimal value) {
        BigDecimal grade = checkGrade(value);
        Exam exam = examRepository.findById(examId).orElseThrow(() -> new NotFoundException("Evaluación no encontrada"));
        if (exam.getType() == AssessmentType.FINAL) {
            throw new BusinessRuleException("Las notas finales se registran a través del acta de final");
        }
        Commission commission = exam.getCommission();
        authorizer.requireCommissionTeacher(commission);
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Inscripción no encontrada"));
        if (!enrollment.getCommission().getId().equals(commission.getId())
                || enrollment.getStatus() != CourseStatus.IN_PROGRESS) {
            throw new BusinessRuleException("El alumno no está cursando en esta comisión");
        }
        requireOpenAttendance(commission);
        if (gradeRepository.findByEnrollmentIdAndExamId(enrollmentId, examId).isPresent()) {
            throw new ConflictException("El alumno ya tiene una nota para esta evaluación");
        }
        if (exam.getType() == AssessmentType.MAKEUP) {
            boolean failedMidterm = gradeRepository
                    .findByEnrollmentIdAndExamId(enrollmentId, exam.getMakeupOf().getId())
                    .filter(g -> g.getValue().compareTo(new BigDecimal("6")) < 0)
                    .isPresent();
            if (!failedMidterm) {
                throw new BusinessRuleException("Solo se permite un recuperatorio para un parcial desaprobado");
            }
        }
        Grade saved = new Grade();
        saved.setEnrollment(enrollment);
        saved.setExam(exam);
        saved.setValue(grade);
        saved.setDate(LocalDateTime.now());
        saved = gradeRepository.save(saved);
        updateAverage(enrollment);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Grade> listGrades(Long examId) {
        return gradeRepository.findByExamId(examId);
    }

    @Override
    @Transactional
    public Grade modifyGrade(Long gradeId, BigDecimal value) {
        BigDecimal newValue = checkGrade(value);
        Grade grade = gradeRepository.findById(gradeId).orElseThrow(() -> new NotFoundException("Nota no encontrada"));
        Exam exam = grade.getExam();
        authorizer.requireCommissionTeacher(exam.getCommission());
        boolean isFinal = exam.getType() == AssessmentType.FINAL;
        if (isFinal) {
            FinalRecord record = finalRecordRepository.findByExamId(exam.getId())
                    .orElseThrow(() -> new NotFoundException("Acta de final no encontrada"));
            if (record.getStatus() == RecordStatus.CLOSED) {
                throw new ConflictException("El acta de final está cerrada");
            }
        } else {
            requireOpenAttendance(exam.getCommission());
        }
        String oldValue = grade.getValue().toPlainString();
        grade.setValue(newValue);
        grade.setDate(LocalDateTime.now());
        gradeRepository.save(grade);
        auditService.record("GRADE_UPDATE", "grade", gradeId, oldValue, newValue.toPlainString(), null);
        if (!isFinal) {
            updateAverage(grade.getEnrollment());
        }
        return grade;
    }

    // Status is fixed when attendance closes (RN-18/21); here only the running average is kept
    private void updateAverage(Enrollment enrollment) {
        enrollment.setAverage(calculator.average(gradeRepository.findByEnrollmentId(enrollment.getId())));
        enrollmentRepository.save(enrollment);
    }
}
