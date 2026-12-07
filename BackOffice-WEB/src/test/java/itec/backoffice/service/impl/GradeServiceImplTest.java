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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GradeServiceImplTest {

    private ExamRepository examRepository;
    private GradeRepository gradeRepository;
    private EnrollmentRepository enrollmentRepository;
    private FinalRecordRepository finalRecordRepository;
    private Authorizer authorizer;
    private AuditService auditService;
    private GradeServiceImpl service;

    private Commission commission;
    private Exam midterm;
    private Enrollment enrollment;

    @BeforeEach
    void setUp() {
        examRepository = mock(ExamRepository.class);
        gradeRepository = mock(GradeRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        finalRecordRepository = mock(FinalRecordRepository.class);
        authorizer = mock(Authorizer.class);
        auditService = mock(AuditService.class);
        service = new GradeServiceImpl(examRepository, gradeRepository, mock(CommissionRepository.class),
                enrollmentRepository, finalRecordRepository, new CourseStatusCalculator(), authorizer, auditService);

        commission = new Commission();
        commission.setId(1L);
        midterm = exam(10L, AssessmentType.MIDTERM, null);
        enrollment = new Enrollment();
        enrollment.setId(100L);
        enrollment.setCommission(commission);
        enrollment.setStatus(CourseStatus.IN_PROGRESS);

        when(examRepository.findById(10L)).thenReturn(Optional.of(midterm));
        when(enrollmentRepository.findById(100L)).thenReturn(Optional.of(enrollment));
        when(gradeRepository.save(any(Grade.class))).thenAnswer(i -> i.getArgument(0));
    }

    private Exam exam(Long id, AssessmentType type, Exam makeupOf) {
        Exam e = new Exam();
        e.setId(id);
        e.setCommission(commission);
        e.setType(type);
        e.setDate(LocalDate.of(2026, 5, 1));
        e.setMakeupOf(makeupOf);
        return e;
    }

    private Grade grade(Long id, Exam exam, String value) {
        Grade g = new Grade();
        g.setId(id);
        g.setExam(exam);
        g.setEnrollment(enrollment);
        g.setValue(new BigDecimal(value));
        return g;
    }

    @Test
    void outOfRangeOrTooManyDecimalsIsRejected() {
        for (String value : List.of("-0.1", "10.1", "7.55")) {
            assertThatThrownBy(() -> service.registerGrade(10L, 100L, new BigDecimal(value)))
                    .isInstanceOf(BusinessRuleException.class);
        }
        verify(gradeRepository, never()).save(any());
    }

    @Test
    void validGradeIsSavedAndAverageUpdated() {
        Grade saved = grade(1L, midterm, "7.5");
        when(gradeRepository.findByEnrollmentId(100L)).thenReturn(List.of(saved));

        Grade result = service.registerGrade(10L, 100L, new BigDecimal("7.5"));

        assertThat(result.getValue()).isEqualByComparingTo("7.5");
        assertThat(enrollment.getAverage()).isEqualByComparingTo("7.50");
    }

    @Test
    void otherTeacherIsDenied() {
        doThrow(new AccessDeniedException("no")).when(authorizer).requireCommissionTeacher(commission);

        assertThatThrownBy(() -> service.registerGrade(10L, 100L, new BigDecimal("7")))
                .isInstanceOf(AccessDeniedException.class);
        verify(gradeRepository, never()).save(any());
    }

    @Test
    void studentNotEnrolledInCommissionIsRejected() {
        Commission other = new Commission();
        other.setId(2L);
        enrollment.setCommission(other);

        assertThatThrownBy(() -> service.registerGrade(10L, 100L, new BigDecimal("7")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("no está cursando");
    }

    @Test
    void makeupOnlyForFailedMidterm() {
        Exam makeup = exam(11L, AssessmentType.MAKEUP, midterm);
        when(examRepository.findById(11L)).thenReturn(Optional.of(makeup));
        when(gradeRepository.findByEnrollmentIdAndExamId(100L, 10L))
                .thenReturn(Optional.of(grade(1L, midterm, "6.0")));

        assertThatThrownBy(() -> service.registerGrade(11L, 100L, new BigDecimal("9")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("parcial desaprobado");

        when(gradeRepository.findByEnrollmentIdAndExamId(100L, 10L))
                .thenReturn(Optional.of(grade(1L, midterm, "5.9")));
        assertThat(service.registerGrade(11L, 100L, new BigDecimal("9")).getValue()).isEqualByComparingTo("9.0");
    }

    @Test
    void modificationIsAuditedWithOldAndNewValue() {
        when(gradeRepository.findById(1L)).thenReturn(Optional.of(grade(1L, midterm, "5.0")));

        Grade result = service.modifyGrade(1L, new BigDecimal("6.5"));

        assertThat(result.getValue()).isEqualByComparingTo("6.5");
        verify(auditService).record("GRADE_UPDATE", "grade", 1L, "5.0", "6.5", null);
    }

    @Test
    void modificationOfFinalGradeInClosedRecordIsRejected() {
        Exam fin = exam(12L, AssessmentType.FINAL, null);
        FinalRecord record = new FinalRecord();
        record.setStatus(RecordStatus.CLOSED);
        when(gradeRepository.findById(2L)).thenReturn(Optional.of(grade(2L, fin, "4.0")));
        when(finalRecordRepository.findByExamId(12L)).thenReturn(Optional.of(record));

        assertThatThrownBy(() -> service.modifyGrade(2L, new BigDecimal("6")))
                .isInstanceOf(ConflictException.class);
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }
}
