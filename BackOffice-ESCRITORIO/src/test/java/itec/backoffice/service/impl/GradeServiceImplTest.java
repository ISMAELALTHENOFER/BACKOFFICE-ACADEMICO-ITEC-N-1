package itec.backoffice.service.impl;

import itec.backoffice.dao.CommissionJpaController;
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
import itec.backoffice.model.Teacher;
import itec.backoffice.model.User;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GradeServiceImplTest {

    private ExamJpaController examDao;
    private GradeJpaController gradeDao;
    private CommissionJpaController commissionDao;
    private EnrollmentJpaController enrollmentDao;
    private FinalRecordJpaController finalRecordDao;
    private AuditService auditService;
    private GradeServiceImpl service;

    private User teacherUser;
    private Commission commission;
    private Exam midterm;
    private Enrollment enrollment;

    @BeforeEach
    void setUp() {
        examDao = mock(ExamJpaController.class);
        gradeDao = mock(GradeJpaController.class);
        commissionDao = mock(CommissionJpaController.class);
        enrollmentDao = mock(EnrollmentJpaController.class);
        finalRecordDao = mock(FinalRecordJpaController.class);
        auditService = mock(AuditService.class);
        service = new GradeServiceImpl(examDao, gradeDao, commissionDao, enrollmentDao, finalRecordDao,
                new CourseStatusCalculator(), auditService);

        teacherUser = user(50L, Role.TEACHER);
        Teacher teacher = new Teacher();
        teacher.setUser(teacherUser);
        commission = new Commission();
        commission.setId(1L);
        commission.setTeacher(teacher);
        midterm = exam(10L, AssessmentType.MIDTERM, null);
        enrollment = new Enrollment();
        enrollment.setId(100L);
        enrollment.setCommission(commission);
        enrollment.setStatus(CourseStatus.IN_PROGRESS);

        when(examDao.findById(10L)).thenReturn(Optional.of(midterm));
        when(enrollmentDao.findById(100L)).thenReturn(Optional.of(enrollment));
        when(gradeDao.save(any(Grade.class))).thenAnswer(i -> i.getArgument(0));
        Session.start(teacherUser);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static User user(Long id, Role role) {
        User u = new User();
        u.setId(id);
        u.setRoles(Set.of(role));
        return u;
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
        verify(gradeDao, never()).save(any());
    }

    @Test
    void validGradeIsSavedAndAverageUpdated() {
        Grade saved = grade(1L, midterm, "7.5");
        when(gradeDao.findByEnrollmentId(100L)).thenReturn(List.of(saved));

        Grade result = service.registerGrade(10L, 100L, new BigDecimal("7.5"));

        assertThat(result.getValue()).isEqualByComparingTo("7.5");
        assertThat(enrollment.getAverage()).isEqualByComparingTo("7.50");
        verify(enrollmentDao).save(enrollment);
    }

    @Test
    void otherTeacherIsDenied() {
        Session.start(user(51L, Role.TEACHER));

        assertThatThrownBy(() -> service.registerGrade(10L, 100L, new BigDecimal("7")))
                .isInstanceOf(AccessDeniedException.class);
        verify(gradeDao, never()).save(any());
    }

    @Test
    void unauthorizedRoleIsRejected() {
        Session.start(user(50L, Role.STUDENT));

        assertThatThrownBy(() -> service.registerGrade(10L, 100L, new BigDecimal("7")))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.listExams(1L)).isInstanceOf(AccessDeniedException.class);
        verify(gradeDao, never()).save(any());
    }

    @Test
    void teacherOnlySeesOwnCommissionsAndStaffSeesAll() {
        service.commissions();
        verify(commissionDao).search(null, null, 50L);

        Session.start(user(60L, Role.STAFF));
        service.commissions();
        verify(commissionDao).search(null, null, null);
    }

    @Test
    void studentNotEnrolledInCommissionIsRejected() {
        Commission other = new Commission();
        other.setId(2L);
        enrollment.setCommission(other);

        assertThatThrownBy(() -> service.registerGrade(10L, 100L, new BigDecimal("7")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not enrolled");
    }

    @Test
    void makeupOnlyForFailedMidterm() {
        Exam makeup = exam(11L, AssessmentType.MAKEUP, midterm);
        when(examDao.findById(11L)).thenReturn(Optional.of(makeup));
        when(gradeDao.findByEnrollmentIdAndExamId(100L, 10L))
                .thenReturn(Optional.of(grade(1L, midterm, "6.0")));

        assertThatThrownBy(() -> service.registerGrade(11L, 100L, new BigDecimal("9")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("failed midterm");

        when(gradeDao.findByEnrollmentIdAndExamId(100L, 10L))
                .thenReturn(Optional.of(grade(1L, midterm, "5.9")));
        assertThat(service.registerGrade(11L, 100L, new BigDecimal("9")).getValue()).isEqualByComparingTo("9.0");
    }

    @Test
    void makeupMustReferToMidtermOfSameCommission() {
        when(commissionDao.findById(1L)).thenReturn(Optional.of(commission));
        when(examDao.findById(12L)).thenReturn(Optional.of(exam(12L, AssessmentType.PRACTICAL_ASSIGNMENT, null)));

        assertThatThrownBy(() -> service.createExam(1L, AssessmentType.MAKEUP, LocalDate.of(2026, 6, 1), null, 12L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("makeup must refer");
        verify(examDao, never()).save(any());
    }

    @Test
    void modificationIsAuditedWithOldAndNewValue() {
        when(gradeDao.findById(1L)).thenReturn(Optional.of(grade(1L, midterm, "5.0")));

        Grade result = service.modifyGrade(1L, new BigDecimal("6.5"));

        assertThat(result.getValue()).isEqualByComparingTo("6.5");
        verify(auditService).record("GRADE_UPDATE", "grade", 1L, "5.0", "6.5", null);
    }

    @Test
    void modificationOfFinalGradeInClosedRecordIsRejected() {
        Exam fin = exam(12L, AssessmentType.FINAL, null);
        FinalRecord record = new FinalRecord();
        record.setStatus(RecordStatus.CLOSED);
        when(gradeDao.findById(2L)).thenReturn(Optional.of(grade(2L, fin, "4.0")));
        when(finalRecordDao.findByExamId(12L)).thenReturn(Optional.of(record));

        assertThatThrownBy(() -> service.modifyGrade(2L, new BigDecimal("6")))
                .isInstanceOf(ConflictException.class);
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }
}
