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
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.Subject;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.User;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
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

class FinalRecordServiceImplTest {

    private FinalRecordJpaController finalRecordDao;
    private EnrollmentJpaController enrollmentDao;
    private GradeJpaController gradeDao;
    private PrerequisiteValidator prerequisiteValidator;
    private AuditService auditService;
    private FinalRecordServiceImpl service;

    private User teacherUser;
    private FinalRecord record;
    private Exam finalExam;
    private Enrollment enrollment;

    @BeforeEach
    void setUp() {
        finalRecordDao = mock(FinalRecordJpaController.class);
        enrollmentDao = mock(EnrollmentJpaController.class);
        gradeDao = mock(GradeJpaController.class);
        prerequisiteValidator = mock(PrerequisiteValidator.class);
        auditService = mock(AuditService.class);
        service = new FinalRecordServiceImpl(finalRecordDao, mock(ExamJpaController.class),
                mock(CommissionJpaController.class), enrollmentDao, gradeDao, prerequisiteValidator,
                new CourseStatusCalculator(), auditService);

        teacherUser = user(50L, Role.TEACHER);
        Teacher teacher = new Teacher();
        teacher.setUser(teacherUser);
        Subject subject = new Subject();
        subject.setId(5L);
        Commission commission = new Commission();
        commission.setId(1L);
        commission.setSubject(subject);
        commission.setTeacher(teacher);
        finalExam = new Exam();
        finalExam.setId(20L);
        finalExam.setType(AssessmentType.FINAL);
        finalExam.setCommission(commission);
        record = new FinalRecord();
        record.setId(30L);
        record.setExam(finalExam);
        record.setStatus(RecordStatus.OPEN);

        User user = new User();
        user.setName("Ana");
        user.setLastName("Diaz");
        Student student = new Student();
        student.setId(7L);
        student.setUser(user);
        StudentCareer career = new StudentCareer();
        career.setStudent(student);
        enrollment = new Enrollment();
        enrollment.setId(100L);
        enrollment.setCommission(commission);
        enrollment.setStudentCareer(career);
        enrollment.setStatus(CourseStatus.REGULAR);

        when(finalRecordDao.findById(30L)).thenReturn(Optional.of(record));
        when(enrollmentDao.findById(100L)).thenReturn(Optional.of(enrollment));
        when(enrollmentDao.findByCommissionId(1L)).thenReturn(List.of(enrollment));
        when(prerequisiteValidator.missing(7L, 5L)).thenReturn(List.of());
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

    private Grade finalGrade(String value) {
        Grade g = new Grade();
        g.setExam(finalExam);
        g.setEnrollment(enrollment);
        g.setValue(new BigDecimal(value));
        return g;
    }

    @Test
    void nonRegularStudentCannotGetFinalGrade() {
        enrollment.setStatus(CourseStatus.PROMOTED);

        assertThatThrownBy(() -> service.registerFinalGrade(30L, 100L, new BigDecimal("7")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("REGULAR");
        verify(gradeDao, never()).save(any());
    }

    @Test
    void missingPrerequisitesDenyFinalGrade() {
        Subject prerequisite = new Subject();
        prerequisite.setName("Math I");
        when(prerequisiteValidator.missing(7L, 5L)).thenReturn(List.of(prerequisite));

        assertThatThrownBy(() -> service.registerFinalGrade(30L, 100L, new BigDecimal("7")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Math I");
        verify(gradeDao, never()).save(any());
    }

    @Test
    void eligibleStudentGetsFinalGrade() {
        assertThat(service.registerFinalGrade(30L, 100L, new BigDecimal("7")).getValue())
                .isEqualByComparingTo("7.0");
    }

    @Test
    void closeRequiresEveryFinalGrade() {
        when(gradeDao.findByExamId(20L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.close(30L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Diaz Ana");
        assertThat(record.getStatus()).isEqualTo(RecordStatus.OPEN);
    }

    @Test
    void closeStoresFinalResultAndAudits() {
        when(gradeDao.findByExamId(20L)).thenReturn(List.of(finalGrade("5.9")));

        service.close(30L);

        assertThat(record.getStatus()).isEqualTo(RecordStatus.CLOSED);
        assertThat(record.getClosedBy()).isSameAs(teacherUser);
        assertThat(record.getClosedAt()).isNotNull();
        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.FAILED);
        assertThat(enrollment.getFinalGrade()).isEqualByComparingTo("5.9");
        verify(enrollmentDao).saveAll(List.of(enrollment));
        verify(finalRecordDao).save(record);
        verify(auditService).record("FINAL_RECORD_CLOSE", "final_record", 30L, "OPEN", "CLOSED", null);
    }

    @Test
    void reopenRequiresReasonAndIsAudited() {
        Session.start(user(60L, Role.STAFF));
        record.setStatus(RecordStatus.CLOSED);
        enrollment.setStatus(CourseStatus.PASSED);
        enrollment.setFinalGrade(new BigDecimal("8.0"));
        when(gradeDao.findByExamId(20L)).thenReturn(List.of(finalGrade("8.0")));

        assertThatThrownBy(() -> service.reopen(30L, " "))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(record.getStatus()).isEqualTo(RecordStatus.CLOSED);

        service.reopen(30L, "Typo in grade");

        assertThat(record.getStatus()).isEqualTo(RecordStatus.OPEN);
        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.REGULAR);
        assertThat(enrollment.getFinalGrade()).isNull();
        verify(auditService).record("FINAL_RECORD_REOPEN", "final_record", 30L, "CLOSED", "OPEN", "Typo in grade");
    }

    @Test
    void teacherCannotReopen() {
        record.setStatus(RecordStatus.CLOSED);

        assertThatThrownBy(() -> service.reopen(30L, "Typo in grade"))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(record.getStatus()).isEqualTo(RecordStatus.CLOSED);
        verify(finalRecordDao, never()).save(any());
    }
}
