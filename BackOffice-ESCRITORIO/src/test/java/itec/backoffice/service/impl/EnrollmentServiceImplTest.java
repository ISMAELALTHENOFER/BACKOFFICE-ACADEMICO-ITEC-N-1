package itec.backoffice.service.impl;

import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.dao.StudentCareerJpaController;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.model.User;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EnrollmentServiceImplTest {

    private EnrollmentJpaController enrollments;
    private CommissionJpaController commissions;
    private PrerequisiteValidator prerequisites;
    private EnrollmentServiceImpl service;
    private StudentCareer studentCareer;
    private Commission commission;

    private static User user(Role role) {
        User u = new User();
        u.setId(1L);
        u.setRoles(Set.of(role));
        return u;
    }

    @BeforeEach
    void setUp() {
        Session.start(user(Role.STAFF));
        enrollments = mock(EnrollmentJpaController.class);
        StudentCareerJpaController studentCareers = mock(StudentCareerJpaController.class);
        commissions = mock(CommissionJpaController.class);
        prerequisites = mock(PrerequisiteValidator.class);
        service = new EnrollmentServiceImpl(enrollments, studentCareers, commissions, prerequisites);

        StudyPlan plan = new StudyPlan();
        plan.setId(1L);
        Student student = new Student();
        student.setId(10L);
        student.setStatus(PersonStatus.ACTIVE);
        studentCareer = new StudentCareer();
        studentCareer.setId(100L);
        studentCareer.setStudent(student);
        studentCareer.setStudyPlan(plan);
        Subject subject = new Subject();
        subject.setId(20L);
        subject.setStudyPlan(plan);
        subject.setStatus(SubjectStatus.ACTIVE);
        commission = new Commission();
        commission.setId(200L);
        commission.setSubject(subject);

        when(studentCareers.findById(100L)).thenReturn(Optional.of(studentCareer));
        when(commissions.findById(200L)).thenReturn(Optional.of(commission));
        when(prerequisites.missing(10L, 20L)).thenReturn(List.of());
        when(enrollments.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void enrollsActiveStudentInProgress() {
        Enrollment e = service.enroll(100L, 200L);

        assertThat(e.getStatus()).isEqualTo(CourseStatus.IN_PROGRESS);
        assertThat(e.getStudentCareer()).isSameAs(studentCareer);
        assertThat(e.getCommission()).isSameAs(commission);
        assertThat(e.getEnrolledAt()).isNotNull();
        verify(enrollments).save(e);
    }

    @Test
    void teacherCannotEnroll() {
        Session.start(user(Role.TEACHER));

        assertThatThrownBy(() -> service.enroll(100L, 200L)).isInstanceOf(AccessDeniedException.class);
        verify(enrollments, never()).save(any());
    }

    @Test
    void rejectsInactiveStudent() {
        studentCareer.getStudent().setStatus(PersonStatus.INACTIVE);

        assertThatThrownBy(() -> service.enroll(100L, 200L))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Inactive student");
        verify(enrollments, never()).save(any());
    }

    @Test
    void rejectsInactiveSubject() {
        commission.getSubject().setStatus(SubjectStatus.INACTIVE);

        assertThatThrownBy(() -> service.enroll(100L, 200L))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Inactive subject");
        verify(enrollments, never()).save(any());
    }

    @Test
    void rejectsSubjectOutsideStudentPlan() {
        StudyPlan other = new StudyPlan();
        other.setId(2L);
        commission.getSubject().setStudyPlan(other);

        assertThatThrownBy(() -> service.enroll(100L, 200L))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("study plan");
    }

    @Test
    void rejectsDuplicateActiveEnrollmentInSameSubject() {
        when(enrollments.existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(eq(10L), eq(20L), anyCollection()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.enroll(100L, 200L)).isInstanceOf(ConflictException.class);
        verify(enrollments, never()).save(any());
    }

    @Test
    void retakeInAnotherCycleIsAllowed() {
        service.enroll(100L, 200L);

        // A previous RETAKE/DROPPED enrollment must not count as a duplicate
        verify(enrollments).existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(eq(10L), eq(20L),
                argThat(statuses -> statuses.contains(CourseStatus.IN_PROGRESS)
                        && !statuses.contains(CourseStatus.RETAKE) && !statuses.contains(CourseStatus.DROPPED)));
    }

    @Test
    void rejectsMissingPrerequisitesListingThem() {
        Subject p1 = new Subject();
        p1.setCode("MAT1");
        p1.setName("Math I");
        Subject p2 = new Subject();
        p2.setCode("PRG1");
        p2.setName("Programming I");
        when(prerequisites.missing(10L, 20L)).thenReturn(List.of(p1, p2));

        assertThatThrownBy(() -> service.enroll(100L, 200L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("MAT1 Math I").hasMessageContaining("PRG1 Programming I");
        verify(enrollments, never()).save(any());
    }

    @Test
    void unknownCommissionIsNotFound() {
        when(commissions.findById(200L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.enroll(100L, 200L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void listRequiresExactlyOneFilter() {
        assertThatThrownBy(() -> service.list(null, null)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.list(1L, 2L)).isInstanceOf(BusinessRuleException.class);
    }
}
