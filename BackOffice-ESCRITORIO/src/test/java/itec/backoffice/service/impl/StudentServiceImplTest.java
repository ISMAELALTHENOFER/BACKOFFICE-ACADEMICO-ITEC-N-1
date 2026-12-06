package itec.backoffice.service.impl;

import itec.backoffice.model.Career;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.User;
import itec.backoffice.dao.StudentCareerJpaController;
import itec.backoffice.dao.StudentJpaController;
import itec.backoffice.dao.StudyPlanJpaController;
import itec.backoffice.dao.UserJpaController;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.StudentService.PersonData;
import itec.backoffice.service.StudentService.PersonUpdate;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StudentServiceImplTest {

    private static final PersonData VALID =
            new PersonData("jdoe", "secret", "John", "Doe", "12345678", "jdoe@mail.com", "3794123456");

    private UserJpaController users;
    private StudentJpaController students;
    private StudentCareerJpaController studentCareers;
    private StudyPlanJpaController plans;
    private PasswordEncoder encoder;
    private StudentServiceImpl service;

    @BeforeEach
    void setUp() {
        users = mock(UserJpaController.class);
        students = mock(StudentJpaController.class);
        studentCareers = mock(StudentCareerJpaController.class);
        plans = mock(StudyPlanJpaController.class);
        encoder = mock(PasswordEncoder.class);
        when(encoder.encode("secret")).thenReturn("hash");
        when(users.save(any())).thenAnswer(i -> i.getArgument(0));
        when(students.save(any())).thenAnswer(i -> i.getArgument(0));
        when(studentCareers.save(any())).thenAnswer(i -> i.getArgument(0));
        service = new StudentServiceImpl(students, users, studentCareers, plans, encoder);
        Session.start(userWithRole(Role.STAFF));
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void teacherCannotManageStudents() {
        Session.start(userWithRole(Role.TEACHER));

        assertThatThrownBy(() -> service.create(VALID)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.list()).isInstanceOf(AccessDeniedException.class);
        verify(users, never()).save(any());
    }

    static User userWithRole(Role role) {
        User user = new User();
        user.setId(99L);
        user.setRoles(Set.of(role));
        return user;
    }

    @Test
    void createBuildsActiveStudentWithStudentRoleAndHashedPassword() {
        Student student = service.create(VALID);

        assertThat(student.getStatus()).isEqualTo(PersonStatus.ACTIVE);
        assertThat(student.getUser().getRoles()).containsExactly(Role.STUDENT);
        assertThat(student.getUser().getPassword()).isEqualTo("hash");
        assertThat(student.getUser().isActive()).isTrue();
        assertThat(student.getUser().getDni()).isEqualTo("12345678");
        verify(students).save(student);
    }

    @Test
    void createRejectsDuplicateDni() {
        when(users.existsByDni("12345678")).thenReturn(true);

        assertThatThrownBy(() -> service.create(VALID))
                .isInstanceOf(ConflictException.class).hasMessage("DNI already registered");
        verify(students, never()).save(any());
    }

    @Test
    void createRejectsInvalidEmail() {
        PersonData data = new PersonData("jdoe", "secret", "John", "Doe", "12345678", "not-an-email", null);

        assertThatThrownBy(() -> service.create(data))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Invalid email");
    }

    @Test
    void createRejectsMissingRequiredField() {
        PersonData data = new PersonData("jdoe", "secret", " ", "Doe", "12345678", "jdoe@mail.com", null);

        assertThatThrownBy(() -> service.create(data))
                .isInstanceOf(BusinessRuleException.class).hasMessage("name is required");
    }

    @Test
    void createRejectsInvalidDniAndPhone() {
        PersonData badDni = new PersonData("jdoe", "secret", "John", "Doe", "12ab", "jdoe@mail.com", null);
        PersonData badPhone = new PersonData("jdoe", "secret", "John", "Doe", "12345678", "jdoe@mail.com", "12");

        assertThatThrownBy(() -> service.create(badDni)).hasMessage("DNI must have 7 or 8 digits");
        assertThatThrownBy(() -> service.create(badPhone)).hasMessage("Phone must have 6 to 15 digits");
    }

    @Test
    void getByDniNotFound() {
        when(students.findByUserDni("99999999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByDni("99999999"))
                .isInstanceOf(NotFoundException.class).hasMessage("Student not found");
    }

    @Test
    void modifyUpdatesPersonalDataAndUpdatedAt() {
        Student student = student(PersonStatus.ACTIVE);
        when(students.findById(1L)).thenReturn(Optional.of(student));

        service.modify(1L, new PersonUpdate("Jane", "Roe", "jane@mail.com", null));

        assertThat(student.getUser().getName()).isEqualTo("Jane");
        assertThat(student.getUser().getEmail()).isEqualTo("jane@mail.com");
        assertThat(student.getUser().getDni()).isEqualTo("12345678");
        assertThat(student.getUser().getUpdatedAt()).isNotNull();
        verify(users).save(student.getUser());
    }

    @Test
    void modifyRejectsEmailOfAnotherUser() {
        when(students.findById(1L)).thenReturn(Optional.of(student(PersonStatus.ACTIVE)));
        when(users.existsByEmail("taken@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> service.modify(1L, new PersonUpdate("Jane", "Roe", "taken@mail.com", null)))
                .isInstanceOf(ConflictException.class).hasMessage("Email already registered");
    }

    @Test
    void modifyNotFound() {
        when(students.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.modify(1L, new PersonUpdate("Jane", "Roe", "jane@mail.com", null)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void dropIsLogicalAndTouchesUpdatedAt() {
        Student student = student(PersonStatus.ACTIVE);
        when(students.findById(1L)).thenReturn(Optional.of(student));

        service.drop(1L);

        assertThat(student.getStatus()).isEqualTo(PersonStatus.INACTIVE);
        assertThat(student.getUser().getUpdatedAt()).isNotNull();
        verify(students).save(student);
    }

    @Test
    void enrollInCareerUsesThePlanCareer() {
        Student student = student(PersonStatus.ACTIVE);
        StudyPlan plan = plan();
        when(students.findById(1L)).thenReturn(Optional.of(student));
        when(plans.findById(5L)).thenReturn(Optional.of(plan));

        StudentCareer sc = service.enrollInCareer(1L, 5L, 2026);

        assertThat(sc.getCareer()).isSameAs(plan.getCareer());
        assertThat(sc.getStudyPlan()).isSameAs(plan);
        assertThat(sc.getEnrollmentYear()).isEqualTo(2026);
    }

    @Test
    void inactiveStudentCannotEnrollInCareer() {
        when(students.findById(1L)).thenReturn(Optional.of(student(PersonStatus.INACTIVE)));

        assertThatThrownBy(() -> service.enrollInCareer(1L, 5L, 2026))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Inactive students cannot be enrolled");
        verify(studentCareers, never()).save(any());
    }

    @Test
    void studentCannotEnrollTwiceInSameCareer() {
        when(students.findById(1L)).thenReturn(Optional.of(student(PersonStatus.ACTIVE)));
        when(plans.findById(5L)).thenReturn(Optional.of(plan()));
        when(studentCareers.existsByStudentIdAndCareerId(1L, 7L)).thenReturn(true);

        assertThatThrownBy(() -> service.enrollInCareer(1L, 5L, 2026))
                .isInstanceOf(ConflictException.class)
                .hasMessage("The student is already enrolled in that career");
    }

    static Student student(PersonStatus status) {
        User user = new User();
        user.setId(10L);
        user.setUsername("jdoe");
        user.setName("John");
        user.setLastName("Doe");
        user.setDni("12345678");
        user.setEmail("jdoe@mail.com");
        user.setRoles(Set.of(Role.STUDENT));
        user.setActive(true);
        Student student = new Student();
        student.setId(1L);
        student.setUser(user);
        student.setStatus(status);
        return student;
    }

    private static StudyPlan plan() {
        Career career = new Career();
        career.setId(7L);
        StudyPlan plan = new StudyPlan();
        plan.setId(5L);
        plan.setCareer(career);
        return plan;
    }
}
